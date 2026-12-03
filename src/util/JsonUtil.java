package util;
import dto.UsuarioDTO;

public class JsonUtil {

    public static String escapar(String valor) {
        if (valor == null) {
            return "";
        }
        return valor
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    public static String usuarioDtoAJson(UsuarioDTO u) {
        return "{"
                + "\"idUsuario\":" + u.getIdUsuario() + ","
                + "\"idRol\":" + u.getIdRol() + ","
                + "\"nombre\":\"" + escapar(u.getNombre()) + "\","
                + "\"correoInst\":\"" + escapar(u.getCorreoInst()) + "\","
                + "\"puntos\":" + u.getPuntos() + ","
                + "\"nivel\":" + u.getNivel() + ","
                + "\"activo\":" + u.isActivo()
                + "}";
    }

    public static String errorJson(String mensaje) {
        return "{\"error\":\"" + escapar(mensaje) + "\"}";
    }

    public static String extraerCampo(String json, String campo) {
        if (json == null) {
            return null;
        }
        String patron = "\"" + campo + "\"";
        int idx = json.indexOf(patron);
        if (idx == -1) {
            return null;
        }
        int dosPuntos = json.indexOf(":", idx + patron.length());
        if (dosPuntos == -1) {
            return null;
        }
        int inicioComilla = json.indexOf("\"", dosPuntos + 1);
        if (inicioComilla == -1) {
            return null;
        }
        int finComilla = json.indexOf("\"", inicioComilla + 1);
        if (finComilla == -1) {
            return null;
        }
        return json.substring(inicioComilla + 1, finComilla);
    }
}