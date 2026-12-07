import com.sun.source.tree.AssertTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.DoWhileLoopTree;
import com.sun.source.tree.EnhancedForLoopTree;
import com.sun.source.tree.ForLoopTree;
import com.sun.source.tree.WhileLoopTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreeScanner;
import com.sun.source.util.Trees;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.lang.model.element.Modifier;
import java.util.stream.Stream;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/**
 * Code and JML metrics for the delivery package (E7-3, issue #42). Run through scripts/metrics.sh:
 *
 * <pre>java scripts/Metrics.java [esc-log]</pre>
 *
 * Non-ASCII characters are written as unicode escapes so the file compiles under any default
 * encoding (the single-file launcher has no -encoding option).
 *
 * Parses src/main/java and src/test/java with the JDK's own parser (com.sun.source), so the counts
 * of types and methods are exact. JML is read from the comments: {@code //@ ...} lines and
 * {@code /*@ ... @*}{@code /} blocks. The proved methods come from an ESC log of
 * scripts/verify-esc.sh ("Completed proof of ... - no warnings"). Prints Markdown on stdout.
 */
public final class Metrics {

    /** JML keywords counted, in the order they are printed. */
    static final List<String> KEYWORDS = List.of(
            "normal_behavior", "exceptional_behavior", "behavior", "also",
            "requires", "ensures", "signals", "signals_only", "assignable", "assigns",
            "invariant", "initially", "constraint", "represents", "model", "\\datagroup",
            "maintaining", "loop_invariant", "decreases", "loop_writes", "assert",
            "pure", "spec_pure", "spec_public", "helper", "nullable", "skipesc",
            "\\forall", "\\exists", "\\old", "\\result");

    /** Words that make a JML comment in front of a method a contract. */
    static final Pattern CONTRACT = Pattern.compile(
            "\\b(normal_behavior|exceptional_behavior|behavior|requires|ensures|assignable|signals|signals_only|pure|spec_pure)\\b");

    static final Pattern LOOP_SPEC = Pattern.compile("\\b(maintaining|loop_invariant|decreases|loop_writes)\\b");
    static final Pattern LINE_JML = Pattern.compile("//@(.*)");
    static final Pattern BLOCK_JML = Pattern.compile("/\\*@(.*?)@?\\*/", Pattern.DOTALL);

    /** Totals of one group (a package such as domain, or the tests). */
    static final class Stats {
        int files, classes, interfaces, enums, records, methods, constructors, abstractMethods;
        int linesTotal, linesCode, linesJml, linesComment;
        int methodsWithContract, typesWithInvariant, tests;
        /** Course spreadsheet: types with JML of each kind, and loops with a loop specification. */
        int classesWithJml, subclassesWithJml, abstractsWithJml, implementersWithJml;
        int loops, specifiedLoops, javaAsserts;
        final Map<String, Integer> keywords = new LinkedHashMap<>();
        int proved, skipped;

        Stats() {
            for (String k : KEYWORDS) {
                keywords.put(k, 0);
            }
        }

        void add(Stats o) {
            files += o.files; classes += o.classes; interfaces += o.interfaces; enums += o.enums;
            records += o.records; methods += o.methods; constructors += o.constructors;
            abstractMethods += o.abstractMethods; linesTotal += o.linesTotal; linesCode += o.linesCode;
            linesJml += o.linesJml; linesComment += o.linesComment;
            methodsWithContract += o.methodsWithContract; typesWithInvariant += o.typesWithInvariant;
            tests += o.tests; proved += o.proved; skipped += o.skipped;
            classesWithJml += o.classesWithJml; subclassesWithJml += o.subclassesWithJml;
            abstractsWithJml += o.abstractsWithJml; implementersWithJml += o.implementersWithJml;
            loops += o.loops; specifiedLoops += o.specifiedLoops; javaAsserts += o.javaAsserts;
            o.keywords.forEach((k, v) -> keywords.merge(k, v, Integer::sum));
        }

        int types() {
            return classes + interfaces + enums + records;
        }

        int annotations() {
            return keywords.values().stream().mapToInt(Integer::intValue).sum();
        }
    }

    public static void main(String[] args) throws IOException {
        Path root = Path.of(".");
        Path escLog = args.length > 0 ? Path.of(args[0]) : null;

        Map<String, Stats> main = analyse(root.resolve("src/main/java"), false);
        Map<String, Stats> test = analyse(root.resolve("src/test/java"), true);
        Map<String, int[]> proofs = escLog != null && Files.exists(escLog) ? readProofs(escLog) : Map.of();
        proofs.forEach((group, pr) -> {
            Stats s = main.get(group);
            if (s != null) {
                s.proved += pr[0];
                s.skipped += pr[1];
            }
        });

        Stats mainTotal = new Stats();
        main.values().forEach(mainTotal::add);
        Stats testTotal = new Stats();
        test.values().forEach(testTotal::add);

        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));
        print(main, mainTotal, testTotal, escLog, !proofs.isEmpty());
    }

    // ---------------------------------------------------------------- analysis

    static Map<String, Stats> analyse(Path dir, boolean tests) throws IOException {
        Map<String, Stats> groups = new TreeMap<>();
        if (!Files.isDirectory(dir)) {
            return groups;
        }
        List<Path> files;
        try (Stream<Path> walk = Files.walk(dir)) {
            files = walk.filter(p -> p.toString().endsWith(".java")).sorted().toList();
        }
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        try (StandardJavaFileManager fm = compiler.getStandardFileManager(null, null, StandardCharsets.UTF_8)) {
            Iterable<? extends JavaFileObject> units = fm.getJavaFileObjectsFromPaths(files);
            JavacTask task = (JavacTask) compiler.getTask(null, fm, d -> { }, List.of("-proc:none"), null, units);
            Trees trees = Trees.instance(task);
            for (CompilationUnitTree cu : task.parse()) {
                String source = cu.getSourceFile().getCharContent(true).toString();
                String pkg = cu.getPackageName() == null ? "" : cu.getPackageName().toString();
                Stats s = groups.computeIfAbsent(group(pkg, tests), g -> new Stats());
                s.files++;
                countLines(source, s);
                countKeywords(source, s);
                new Scanner(trees.getSourcePositions(), cu, source, s).scan(cu, null);
            }
        }
        return groups;
    }

    /** br.ufrn.sigbarbershop.repository.memory -> "repository"; tests are one group. */
    static String group(String pkg, boolean tests) {
        if (tests) {
            return "test";
        }
        String base = "br.ufrn.sigbarbershop";
        if (!pkg.startsWith(base + ".")) {
            return pkg.isEmpty() ? "(default)" : pkg;
        }
        String rest = pkg.substring(base.length() + 1);
        int dot = rest.indexOf('.');
        return dot < 0 ? rest : rest.substring(0, dot);
    }

    /** Visits types and methods; a method has a contract when a JML comment sits right before it. */
    static final class Scanner extends TreeScanner<Void, Void> {
        private final SourcePositions pos;
        private final CompilationUnitTree cu;
        private final String src;
        private final Stats s;

        Scanner(SourcePositions pos, CompilationUnitTree cu, String src, Stats s) {
            this.pos = pos;
            this.cu = cu;
            this.src = src;
            this.s = s;
        }

        @Override
        public Void visitClass(ClassTree c, Void v) {
            switch (c.getKind()) {
                case INTERFACE, ANNOTATION_TYPE -> s.interfaces++;
                case ENUM -> s.enums++;
                case RECORD -> s.records++;
                default -> s.classes++;
            }
            long open = src.indexOf('{', (int) pos.getStartPosition(cu, c));
            long previousEnd = open + 1;
            boolean invariant = false;
            for (Tree member : c.getMembers()) {
                long start = pos.getStartPosition(cu, member);
                long end = pos.getEndPosition(cu, member);
                if (start < 0) {
                    continue; // implicit members (e.g. the canonical constructor of a record)
                }
                String gap = src.substring((int) Math.max(0, Math.min(previousEnd, start)), (int) start);
                if (member instanceof MethodTree m) {
                    if (m.getName().contentEquals("<init>")) {
                        s.constructors++;
                    } else {
                        s.methods++;
                        if (m.getBody() == null) {
                            s.abstractMethods++;
                        }
                    }
                    if (CONTRACT.matcher(jmlText(gap)).find()) {
                        s.methodsWithContract++;
                    }
                    if (m.getModifiers().getAnnotations().stream()
                            .anyMatch(a -> a.getAnnotationType().toString().endsWith("Test"))) {
                        s.tests++;
                    }
                }
                if (Pattern.compile("\\binvariant\\b").matcher(jmlText(gap)).find()) {
                    invariant = true;
                }
                if (end > previousEnd) {
                    previousEnd = end;
                }
            }
            if (invariant) {
                s.typesWithInvariant++;
            }
            countKinds(c);
            return super.visitClass(c, v);
        }

        /** Spreadsheet columns B, D, E and F: the JML of the type itself (nested types are left out). */
        private void countKinds(ClassTree c) {
            int start = (int) pos.getStartPosition(cu, c);
            int end = (int) pos.getEndPosition(cu, c);
            if (start < 0 || end <= start) {
                return;
            }
            StringBuilder own = new StringBuilder(src.substring(start, end));
            for (Tree member : c.getMembers()) {
                if (member instanceof ClassTree) {
                    int ms = (int) pos.getStartPosition(cu, member) - start;
                    int me = (int) pos.getEndPosition(cu, member) - start;
                    for (int i = Math.max(0, ms); i < Math.min(own.length(), me); i++) {
                        own.setCharAt(i, ' ');
                    }
                }
            }
            if (jmlText(own.toString()).isBlank()) {
                return;
            }
            boolean isInterface = c.getKind() == Tree.Kind.INTERFACE;
            boolean isAbstract = c.getModifiers().getFlags().contains(Modifier.ABSTRACT);
            if (!isInterface) {
                s.classesWithJml++;
            }
            if (c.getKind() == Tree.Kind.CLASS && c.getExtendsClause() != null) {
                s.subclassesWithJml++;
            }
            if (isInterface || (c.getKind() == Tree.Kind.CLASS && isAbstract)) {
                s.abstractsWithJml++;
            }
            if (!isInterface && !c.getImplementsClause().isEmpty()) {
                s.implementersWithJml++;
            }
        }

        @Override
        public Void visitForLoop(ForLoopTree t, Void v) {
            loop(t);
            return super.visitForLoop(t, v);
        }

        @Override
        public Void visitEnhancedForLoop(EnhancedForLoopTree t, Void v) {
            loop(t);
            return super.visitEnhancedForLoop(t, v);
        }

        @Override
        public Void visitWhileLoop(WhileLoopTree t, Void v) {
            loop(t);
            return super.visitWhileLoop(t, v);
        }

        @Override
        public Void visitDoWhileLoop(DoWhileLoopTree t, Void v) {
            loop(t);
            return super.visitDoWhileLoop(t, v);
        }

        @Override
        public Void visitAssert(AssertTree t, Void v) {
            s.javaAsserts++;
            return super.visitAssert(t, v);
        }

        /** A loop is specified when the JML lines right above it have a loop clause. */
        private void loop(Tree loop) {
            s.loops++;
            int start = (int) pos.getStartPosition(cu, loop);
            String[] before = src.substring(0, Math.max(0, start)).split("\n", -1);
            StringBuilder jml = new StringBuilder();
            for (int i = before.length - 2; i >= 0; i--) {
                String line = before[i].strip();
                if (!(line.startsWith("//@") || line.startsWith("/*@") || line.startsWith("@") || line.endsWith("@*/"))) {
                    break;
                }
                jml.append(line).append('\n');
            }
            if (LOOP_SPEC.matcher(jml).find()) {
                s.specifiedLoops++;
            }
        }
    }

    /** The JML text (without the //@ and /*@ markers) of a stretch of source. */
    static String jmlText(String text) {
        StringBuilder out = new StringBuilder();
        Matcher line = LINE_JML.matcher(text);
        while (line.find()) {
            out.append(line.group(1)).append('\n');
        }
        Matcher block = BLOCK_JML.matcher(text);
        while (block.find()) {
            out.append(block.group(1)).append('\n');
        }
        return out.toString();
    }

    static void countKeywords(String source, Stats s) {
        String jml = jmlText(source);
        for (String k : KEYWORDS) {
            String word = k.startsWith("\\") ? Pattern.quote(k) + "\\b" : "(?<![\\w\\\\])" + k + "\\b";
            Matcher m = Pattern.compile(word).matcher(jml);
            int n = 0;
            while (m.find()) {
                n++;
            }
            s.keywords.merge(k, n, Integer::sum);
        }
    }

    /** Lines: total, code (has Java code), JML (only JML) and comment (only an ordinary comment). */
    static void countLines(String source, Stats s) {
        boolean inBlock = false;
        boolean blockIsJml = false;
        for (String raw : source.split("\n", -1)) {
            String line = raw.strip();
            s.linesTotal++;
            if (line.isEmpty()) {
                continue;
            }
            if (inBlock) {
                if (line.contains("*/")) {
                    inBlock = false;
                    String after = line.substring(line.indexOf("*/") + 2).strip();
                    if (!after.isEmpty() && !after.startsWith("//")) {
                        s.linesCode++;
                        continue;
                    }
                }
                if (blockIsJml) {
                    s.linesJml++;
                } else {
                    s.linesComment++;
                }
                continue;
            }
            if (line.startsWith("//@")) {
                s.linesJml++;
            } else if (line.startsWith("//")) {
                s.linesComment++;
            } else if (line.startsWith("/*")) {
                boolean jml = line.startsWith("/*@");
                int close = line.indexOf("*/", 2);
                if (close < 0) {
                    inBlock = true;
                    blockIsJml = jml;
                    if (jml) {
                        s.linesJml++;
                    } else {
                        s.linesComment++;
                    }
                } else if (line.substring(close + 2).strip().isEmpty()) {
                    if (jml) {
                        s.linesJml++;
                    } else {
                        s.linesComment++;
                    }
                } else {
                    s.linesCode++; // e.g. "/*@ nullable @*/ String x;"
                }
            } else {
                s.linesCode++;
            }
        }
    }

    /** group -> {proved, skipped}, from an ESC log. */
    static Map<String, int[]> readProofs(Path log) throws IOException {
        Pattern done = Pattern.compile("^Completed proof of ([\\w.]+?)\\.[\\w$<>]+\\(.* - no warnings");
        Pattern skip = Pattern.compile("^Skipping proof of ([\\w.]+?)\\.[\\w$<>]+\\(");
        Map<String, int[]> out = new TreeMap<>();
        for (String line : Files.readAllLines(log, StandardCharsets.UTF_8)) {
            Matcher d = done.matcher(line);
            Matcher k = skip.matcher(line);
            if (d.find()) {
                out.computeIfAbsent(group(packageOf(d.group(1)), false), g -> new int[2])[0]++;
            } else if (k.find()) {
                out.computeIfAbsent(group(packageOf(k.group(1)), false), g -> new int[2])[1]++;
            }
        }
        return out;
    }

    /** "br.ufrn.sigbarbershop.domain.Money" -> "br.ufrn.sigbarbershop.domain" (classes start upper-case). */
    static String packageOf(String qualifiedClass) {
        String[] parts = qualifiedClass.split("\\.");
        List<String> pkg = new ArrayList<>();
        for (String p : parts) {
            if (!p.isEmpty() && Character.isUpperCase(p.charAt(0))) {
                break;
            }
            pkg.add(p);
        }
        return String.join(".", pkg);
    }

    // ---------------------------------------------------------------- output

    static void print(Map<String, Stats> main, Stats total, Stats test, Path escLog, boolean hasProofs) {
        StringBuilder o = new StringBuilder();
        o.append("# 5. M\u00e9tricas\n\n");
        o.append("Gerado por `scripts/metrics.sh` em ").append(LocalDate.now()).append(". N\u00e3o edite \u00e0 m\u00e3o: rode o script de novo.\n\n");
        o.append("- **Fonte:** `src/main/java` (produ\u00e7\u00e3o) e `src/test/java` (testes), lidos com o parser do pr\u00f3prio JDK.\n");
        o.append("- **JML:** contado nos coment\u00e1rios `//@` e `/*@ ... @*/`.\n");
        o.append("- **Provas:** ").append(hasProofs
                ? "log do ESC `" + escLog.toString().replace('\\', '/') + "`"
                : "nenhum log do ESC encontrado (rode `scripts/verify-esc.sh` e depois este script)").append(".\n\n");

        o.append("## 5.1 Resumo\n\n");
        o.append("| M\u00e9trica | Valor |\n|---|---:|\n");
        row(o, "Arquivos `.java` de produ\u00e7\u00e3o", total.files);
        row(o, "Tipos (classes + interfaces + enums + records)", total.types());
        row(o, "Classes", total.classes);
        row(o, "Interfaces", total.interfaces);
        row(o, "Enums", total.enums);
        row(o, "Records", total.records);
        row(o, "M\u00e9todos (sem construtores)", total.methods);
        row(o, "Construtores", total.constructors);
        row(o, "M\u00e9todos e construtores com contrato JML", total.methodsWithContract);
        row(o, "Tipos com invariante JML", total.typesWithInvariant);
        row(o, "Linhas totais", total.linesTotal);
        row(o, "Linhas de c\u00f3digo (LOC, sem coment\u00e1rios e linhas em branco)", total.linesCode);
        row(o, "Linhas de especifica\u00e7\u00e3o JML", total.linesJml);
        row(o, "Linhas de coment\u00e1rio comum", total.linesComment);
        row(o, "Anota\u00e7\u00f5es JML (soma das palavras-chave da \u00a75.3)", total.annotations());
        if (hasProofs) {
            row(o, "M\u00e9todos provados pelo ESC", total.proved);
            row(o, "M\u00e9todos com `skipesc` (justificados em `docs/verification/RESULTS.md`)", total.skipped);
        }
        row(o, "Arquivos de teste", test.files);
        row(o, "M\u00e9todos `@Test`", test.tests);
        row(o, "Linhas de c\u00f3digo de teste (LOC)", test.linesCode);
        o.append('\n');

        o.append("## 5.2 Por pacote\n\n");
        o.append("| Pacote | Arquivos | Tipos | M\u00e9todos | Construtores | Com contrato | Com invariante | LOC | Linhas JML |")
                .append(hasProofs ? " Provados (ESC) | `skipesc` |" : "").append('\n');
        o.append("|---|---:|---:|---:|---:|---:|---:|---:|---:|").append(hasProofs ? "---:|---:|" : "").append('\n');
        main.forEach((g, s) -> line(o, "`" + g + "`", s, hasProofs));
        line(o, "**Total**", total, hasProofs);
        o.append('\n');

        o.append("## 5.3 Anota\u00e7\u00f5es JML por palavra-chave (produ\u00e7\u00e3o)\n\n");
        o.append("| Palavra-chave |");
        main.keySet().forEach(g -> o.append(" `").append(g).append("` |"));
        o.append(" Total |\n|---|");
        main.keySet().forEach(g -> o.append("---:|"));
        o.append("---:|\n");
        for (String k : KEYWORDS) {
            o.append("| `").append(k).append("` |");
            main.values().forEach(s -> o.append(' ').append(s.keywords.get(k)).append(" |"));
            o.append(' ').append(total.keywords.get(k)).append(" |\n");
        }
        o.append('\n');

        o.append("## 5.4 Como os n\u00fameros s\u00e3o contados\n\n");
        o.append("- **Tipos e m\u00e9todos:** inclui tipos aninhados (como os records de DTO) e m\u00e9todos abstratos de interfaces (")
                .append(total.abstractMethods).append(" no total). Construtores impl\u00edcitos n\u00e3o contam.\n");
        o.append("- **Com contrato:** o m\u00e9todo ou construtor tem logo antes de si um coment\u00e1rio JML com `requires`, `ensures`, `assignable`, `signals`, `*_behavior` ou `pure`.\n");
        o.append("- **LOC:** linhas com c\u00f3digo Java. Linhas s\u00f3 de JML ou s\u00f3 de coment\u00e1rio ficam de fora; uma linha com c\u00f3digo e uma anota\u00e7\u00e3o curta, como `/*@ nullable @*/ String x;`, conta como c\u00f3digo.\n");
        o.append("- **Palavras-chave:** cada ocorr\u00eancia conta uma vez. `behavior` n\u00e3o inclui `normal_behavior`/`exceptional_behavior`, e `pure` n\u00e3o inclui `spec_pure`.\n");
        o.append("- **Testes:** `@Test` conta os m\u00e9todos escritos. O Maven executa mais casos, porque a su\u00edte abstrata de contrato dos reposit\u00f3rios roda uma vez para cada implementa\u00e7\u00e3o.\n");
        o.append("- **Provados:** m\u00e9todos com `Completed proof ... - no warnings` no log do ESC, que roda s\u00f3 no conjunto alvo (`verification/targets.txt`).\n\n");
        sheet(o, total);
        System.out.print(o);
    }

    /** Columns of the course spreadsheet ("Planilha com Quantitativos"), in its order. */
    static void sheet(StringBuilder o, Stats t) {
        Map<String, Integer> k = t.keywords;
        o.append("## 5.5 Planilha de quantitativos da disciplina\n\n");
        o.append("Valores da `docs/entrega/planilha-quantitativos.xlsx`, na ordem das colunas da planilha (c\u00f3digo de produ\u00e7\u00e3o).\n\n");
        o.append("| Coluna | Campo da planilha | Valor | Como \u00e9 contado |\n|---|---|---:|---|\n");
        cell(o, "B", "N\u00famero de Classes com Anota\u00e7\u00f5es JML", t.classesWithJml,
                "classes, enums e records com JML no pr\u00f3prio corpo (tipos aninhados contam \u00e0 parte)");
        cell(o, "C", "Quantidade de M\u00e9todos com Anota\u00e7\u00f5es JML", t.methodsWithContract,
                "m\u00e9todos e construtores com contrato logo antes (\u00a75.4)");
        cell(o, "D", "Quantidade de Subclasses com Anota\u00e7\u00f5es JML (Especifica\u00e7\u00e3o de Heran\u00e7a)", t.subclassesWithJml,
                "classes com `extends` e JML");
        cell(o, "E", "Quantidade de Interfaces/Classes Abstratas com Anota\u00e7\u00f5es JML", t.abstractsWithJml,
                "interfaces e classes `abstract` com JML");
        cell(o, "F", "Quantidade de Classes que Implementam Interfaces com Anota\u00e7\u00f5es JML", t.implementersWithJml,
                "classes, enums e records com `implements` e JML");
        cell(o, "G", "invariant", k.get("invariant"), "");
        cell(o, "H", "initially", k.get("initially"), "");
        cell(o, "I", "constraint", k.get("constraint"), "");
        cell(o, "J", "requires", k.get("requires"), "");
        cell(o, "K", "ensures", k.get("ensures"), "");
        cell(o, "L", "assignable ou assigns", k.get("assignable") + k.get("assigns"), "");
        cell(o, "M", "pure", k.get("pure"), "s\u00f3 `pure`; `spec_pure`: " + k.get("spec_pure"));
        cell(o, "N", "helper", k.get("helper"), "");
        cell(o, "O", "normal_behaviour", k.get("normal_behavior"), "grafado `normal_behavior` no c\u00f3digo");
        cell(o, "P", "exceptional_behaviour", k.get("exceptional_behavior"), "grafado `exceptional_behavior` no c\u00f3digo");
        cell(o, "Q", "signals_only", k.get("signals_only"), "");
        cell(o, "R", "also", k.get("also"), "");
        cell(o, "S", "\\forall", k.get("\\forall"), "");
        cell(o, "T", "\\exists", k.get("\\exists"), "");
        cell(o, "U", "assert", k.get("assert") + t.javaAsserts,
                "`assert` em JML (" + k.get("assert") + ") e do Java (" + t.javaAsserts + "), que o OpenJML tamb\u00e9m verifica");
        cell(o, "V", "Loops especificados", t.specifiedLoops,
                "la\u00e7os com `maintaining`/`loop_invariant`/`decreases`/`loop_writes` logo acima (de " + t.loops + " la\u00e7os)");
        cell(o, "W", "Modelos (represents)", k.get("represents"),
                "cl\u00e1usulas `represents`; atributos `model`: " + k.get("model"));
    }

    static void cell(StringBuilder o, String column, String name, int value, String how) {
        o.append("| ").append(column).append(" | ").append(name).append(" | ").append(value).append(" | ")
                .append(how).append(" |\n");
    }

    static void row(StringBuilder o, String name, int value) {
        o.append("| ").append(name).append(" | ").append(value).append(" |\n");
    }

    static void line(StringBuilder o, String name, Stats s, boolean proofs) {
        o.append("| ").append(name).append(" | ").append(s.files).append(" | ").append(s.types()).append(" | ")
                .append(s.methods).append(" | ").append(s.constructors).append(" | ").append(s.methodsWithContract)
                .append(" | ").append(s.typesWithInvariant).append(" | ").append(s.linesCode).append(" | ")
                .append(s.linesJml).append(" |");
        if (proofs) {
            o.append(' ').append(s.proved).append(" | ").append(s.skipped).append(" |");
        }
        o.append('\n');
    }
}
