package br.ufrn.sigbarbershop.http.json;

/** Malformed JSON input; carries the character offset of the error. */
public final class JsonParseException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int position;

    public JsonParseException(String message, int position) {
        super(message + " at position " + position);
        this.position = position;
    }

    public int position() {
        return position;
    }
}
