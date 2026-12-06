# API Java (issue #48): build with Maven, run on a JRE 17.
# docker build -t sig-barbershop-api .   (normally through docker compose)

FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package dependency:copy-dependencies -DincludeScope=runtime

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /src/target/sig-barbershop-java-*.jar app.jar
COPY --from=build /src/target/dependency ./lib
ENV REPOSITORY=mysql \
    API_PORT=8000
EXPOSE 8000
CMD ["java", "-cp", "app.jar:lib/*", "br.ufrn.sigbarbershop.app.Main"]
