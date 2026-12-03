package controller;

import com.sun.net.httpserver.HttpHandler;
import config.DatabaseConfig;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Locale;
import util.HttpUtil;
import util.JsonUtil;

public class AdminAsignaturaController {

    public HttpHandler asignaturasHandler() {
        return exchange -> {
            if (HttpUtil.manejarPreflight(exchange)) {
                return;
            }
            String method = exchange.getRequestMethod();

            if ("GET".equalsIgnoreCase(method)) {
                String sql = "SELECT id_asignatura, codigo_materia, nombre_materia, semestre, creditos "
                        + "FROM ASIGNATURA ORDER BY id_asignatura DESC";
                try (Connection conn = DatabaseConfig.getConnection();
                        PreparedStatement ps = conn.prepareStatement(sql);
                        ResultSet rs = ps.executeQuery()) {
                    StringBuilder sb = new StringBuilder("[");
                    boolean primero = true;
                    while (rs.next()) {
                        if (!primero) {
                            sb.append(",");
                        }
                        primero = false;
                        sb.append(String.format(Locale.ROOT,
                                "{\"idAsignatura\":%d,\"codigoMateria\":\"%s\",\"nombreMateria\":\"%s\",\"semestre\":%d,\"creditos\":%d}",
                                rs.getInt("id_asignatura"),
                                HttpUtil.escaparJson(rs.getString("codigo_materia")),
                                HttpUtil.escaparJson(rs.getString("nombre_materia")),
                                rs.getInt("semestre"),
                                rs.getInt("creditos")));
                    }
                    sb.append("]");
                    HttpUtil.enviarJson(exchange, 200, sb.toString());
                } catch (Exception e) {
                    HttpUtil.enviarJson(exchange, 500,
                            JsonUtil.errorJson("Error al listar asignaturas: " + e.getMessage()));
                }
                return;
            }

            if ("POST".equalsIgnoreCase(method)) {
                try {
                    String body = HttpUtil.leerCuerpo(exchange.getRequestBody());
                    String codigoMateria = HttpUtil.extraerString(body, "codigoMateria", "").trim();
                    if (codigoMateria.isEmpty()) {
                        codigoMateria = HttpUtil.extraerString(body, "codigo", "").trim();
                    }
                    String nombreMateria = HttpUtil.extraerString(body, "nombreMateria", "").trim();
                    if (nombreMateria.isEmpty()) {
                        nombreMateria = HttpUtil.extraerString(body, "nombre", "").trim();
                    }
                    int semestre = HttpUtil.extraerInt(body, "semestre", 1);
                    int creditos = HttpUtil.extraerInt(body, "creditos", 3);

                    if (codigoMateria.isEmpty() || nombreMateria.isEmpty()) {
                        HttpUtil.enviarJson(exchange, 400,
                                JsonUtil.errorJson("codigoMateria y nombreMateria son obligatorios"));
                        return;
                    }

                    String sql = "INSERT INTO ASIGNATURA (codigo_materia, nombre_materia, semestre, creditos) VALUES (?, ?, ?, ?)";
                    try (Connection conn = DatabaseConfig.getConnection();
                            PreparedStatement ps = conn.prepareStatement(sql)) {
                        ps.setString(1, codigoMateria);
                        ps.setString(2, nombreMateria);
                        ps.setInt(3, semestre);
                        ps.setInt(4, creditos);
                        ps.executeUpdate();
                    }
                    HttpUtil.enviarJson(exchange, 200, "{\"mensaje\":\"Asignatura guardada en la base de datos\"}");
                } catch (Exception e) {
                    HttpUtil.enviarJson(exchange, 500,
                            JsonUtil.errorJson("Error al guardar asignatura: " + e.getMessage()));
                }
                return;
            }

            if ("DELETE".equalsIgnoreCase(method)) {
                int idAsignatura = HttpUtil.obtenerParametroInt(exchange, "idAsignatura");
                if (idAsignatura <= 0) {
                    idAsignatura = HttpUtil.obtenerParametroInt(exchange, "id_asignatura");
                }
                if (idAsignatura <= 0) {
                    String body = HttpUtil.leerCuerpo(exchange.getRequestBody());
                    idAsignatura = HttpUtil.extraerInt(body, "idAsignatura", 0);
                    if (idAsignatura <= 0) {
                        idAsignatura = HttpUtil.extraerInt(body, "id_asignatura", 0);
                    }
                }
                if (idAsignatura <= 0) {
                    HttpUtil.enviarJson(exchange, 400, JsonUtil.errorJson("Falta idAsignatura valido para borrar"));
                    return;
                }

                try (Connection conn = DatabaseConfig.getConnection()) {
                    conn.setAutoCommit(false);
                    try {
                        try (PreparedStatement psGrupos = conn.prepareStatement(
                                "DELETE FROM GRUPO_ESTUDIO WHERE id_asignatura = ?")) {
                            psGrupos.setInt(1, idAsignatura);
                            psGrupos.executeUpdate();
                        }

                        int filas;
                        try (PreparedStatement ps = conn.prepareStatement(
                                "DELETE FROM ASIGNATURA WHERE id_asignatura = ?")) {
                            ps.setInt(1, idAsignatura);
                            filas = ps.executeUpdate();
                        }

                        conn.commit();

                        if (filas > 0) {
                            HttpUtil.enviarJson(exchange, 200,
                                    "{\"mensaje\":\"Asignatura eliminada de la base de datos\"}");
                        } else {
                            HttpUtil.enviarJson(exchange, 404, JsonUtil.errorJson("Asignatura no encontrada"));
                        }
                    } catch (Exception ex) {
                        conn.rollback();
                        throw ex;
                    } finally {
                        conn.setAutoCommit(true);
                    }
                } catch (Exception e) {
                    HttpUtil.enviarJson(exchange, 500,
                            JsonUtil.errorJson("No se pudo borrar la asignatura: " + e.getMessage()));
                }
                return;
            }

            HttpUtil.enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido"));
        };
    }
}
