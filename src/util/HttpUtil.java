package util;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;

public class HttpUtil {

    public static void agregarCors(HttpExchange exchange) {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, Authorization");
    }

public static boolean manejarPreflight(HttpExchange exchange) throws IOException {
        agregarCors(exchange);
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.getResponseHeaders().set("Access-Control-Max-Age", "86400");
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
            return true;
        }
        return false;
    }

    public static void enviarJson(HttpExchange exchange, int statusCode, String json) throws IOException {
        agregarCors(exchange);
        String cuerpo = (json == null || json.isEmpty()) ? "{}" : json;
        byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
            os.flush();
        } finally {
            exchange.close();
        }
    }

    public static String leerCuerpo(InputStream is) throws IOException {
        return new String(is.readAllBytes(), StandardCharsets.UTF_8);
    }

    public static int obtenerParametroInt(HttpExchange exchange, String clave) {
        URI uri = exchange.getRequestURI();
        String query = uri == null ? null : uri.getQuery();
        if (query == null || query.isBlank()) {
            return 0;
        }
        String prefijo = clave + "=";
        for (String par : query.split("&")) {
            if (par.startsWith(prefijo)) {
                try {
                    return Integer.parseInt(par.substring(prefijo.length()).trim());
                } catch (NumberFormatException ignored) {
                    return 0;
                }
            }
        }
        return 0;
    }

    public static String escaparJson(String texto) {
        if (texto == null) {
            return "";
        }
        return texto
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    public static String extraerString(String json, String clave, String defecto) {
        if (json == null) {
            return defecto;
        }
        String patron = "\"" + clave + "\"";
        int idx = json.indexOf(patron);
        if (idx == -1) {
            return defecto;
        }
        int dosPuntos = json.indexOf(":", idx + patron.length());
        if (dosPuntos == -1) {
            return defecto;
        }
        int inicioComilla = json.indexOf("\"", dosPuntos + 1);
        if (inicioComilla == -1) {
            return defecto;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = inicioComilla + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '\\' && i + 1 < json.length()) {
                char sig = json.charAt(++i);
                if (sig == 'n') {
                    sb.append('\n');
                } else if (sig == 'r') {
                    sb.append('\r');
                } else if (sig == 't') {
                    sb.append('\t');
                } else {
                    sb.append(sig);
                }
            } else if (c == '"') {
                break;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    public static int extraerInt(String json, String clave, int defecto) {
        if (json == null) {
            return defecto;
        }
        String patron = "\"" + clave + "\"";
        int idx = json.indexOf(patron);
        if (idx == -1) {
            return defecto;
        }
        int dosPuntos = json.indexOf(":", idx + patron.length());
        if (dosPuntos == -1) {
            return defecto;
        }
        int i = dosPuntos + 1;
        while (i < json.length() && Character.isWhitespace(json.charAt(i))) {
            i++;
        }
        if (i < json.length() && json.charAt(i) == '"') {
            i++;
        }
        int inicio = i;
        while (i < json.length() && (Character.isDigit(json.charAt(i)) || (i == inicio && json.charAt(i) == '-'))) {
            i++;
        }
        if (inicio == i) {
            return defecto;
        }
        try {
            return Integer.parseInt(json.substring(inicio, i));
        } catch (NumberFormatException e) {
            return defecto;
        }
    }
} 