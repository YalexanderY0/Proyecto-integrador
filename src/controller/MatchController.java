package controller;

import com.sun.net.httpserver.HttpHandler;
import config.DatabaseConfig;
import dao.MatchDAO;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Locale;
import util.HttpUtil;
import util.JsonUtil;

public class MatchController {

    private final MatchDAO matchDAO;

    public MatchController(MatchDAO matchDAO) {
        this.matchDAO = matchDAO;
    }

    public HttpHandler matchesHandler() {
        return exchange -> {
            if (HttpUtil.manejarPreflight(exchange)) {
                return;
            }
            String method = exchange.getRequestMethod();

            if ("GET".equalsIgnoreCase(method)) {
                int idUsuario = HttpUtil.obtenerParametroInt(exchange, "idUsuario");
                if (idUsuario <= 0) {
                    HttpUtil.enviarJson(exchange, 400, JsonUtil.errorJson("Falta idUsuario valido"));
                    return;
                }

                String sql = "SELECT u.id_usuario, u.nombre, u.correo_inst, u.puntos, u.nivel, "
                        + "COALESCE(p.carrera, 'Sin carrera registrada') AS carrera, "
                        + "COALESCE(p.semestre, 1) AS semestre, "
                        + "COALESCE(p.biografia, '') AS biografia, "
                        + "COALESCE(m.estado, 'NINGUNO') AS estado_match, "
                        + "COALESCE(m.id_solicitante, 0) AS id_solicitante, "
                        + "COALESCE(m.porcentaje_compatibilidad, 75.0) AS compatibilidad "
                        + "FROM USUARIO u "
                        + "LEFT JOIN PERFIL_ACADEMICO p ON u.id_usuario = p.id_usuario "
                        + "LEFT JOIN MATCH_COMPATIBILIDAD m "
                        + "ON m.id_usuario_1 = LEAST(?, u.id_usuario) "
                        + "AND m.id_usuario_2 = GREATEST(?, u.id_usuario) "
                        + "WHERE u.id_usuario <> ? AND u.activo = 1 "
                        + "ORDER BY u.puntos DESC, u.nombre ASC";

                try (Connection conn = DatabaseConfig.getConnection();
                        PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setInt(1, idUsuario);
                    ps.setInt(2, idUsuario);
                    ps.setInt(3, idUsuario);
                    try (ResultSet rs = ps.executeQuery()) {
                        StringBuilder sb = new StringBuilder("[");
                        boolean primero = true;
                        while (rs.next()) {
                            if (!primero) {
                                sb.append(",");
                            }
                            primero = false;
                            sb.append(String.format(Locale.US,
                                    "{\"idUsuario\":%d,\"nombre\":\"%s\",\"correoInst\":\"%s\",\"puntos\":%d,\"nivel\":%d,\"carrera\":\"%s\",\"semestre\":%d,\"biografia\":\"%s\",\"estadoMatch\":\"%s\",\"idSolicitante\":%d,\"compatibilidad\":%.1f}",
                                    rs.getInt("id_usuario"),
                                    HttpUtil.escaparJson(rs.getString("nombre")),
                                    HttpUtil.escaparJson(rs.getString("correo_inst")),
                                    rs.getInt("puntos"),
                                    rs.getInt("nivel"),
                                    HttpUtil.escaparJson(rs.getString("carrera")),
                                    rs.getInt("semestre"),
                                    HttpUtil.escaparJson(rs.getString("biografia")),
                                    HttpUtil.escaparJson(rs.getString("estado_match")),
                                    rs.getInt("id_solicitante"),
                                    rs.getDouble("compatibilidad")));
                        }
                        sb.append("]");
                        HttpUtil.enviarJson(exchange, 200, sb.toString());
                    }
                } catch (Exception e) {
                    HttpUtil.enviarJson(exchange, 500,
                            JsonUtil.errorJson("Error al consultar compatibilidades: " + e.getMessage()));
                }
                return;
            }

            if ("POST".equalsIgnoreCase(method)) {
                try {
                    String body = HttpUtil.leerCuerpo(exchange.getRequestBody());
                    int idSolicitante = HttpUtil.extraerInt(body, "idSolicitante", 0);
                    int idDestino = HttpUtil.extraerInt(body, "idDestino", 0);
                    int compat = HttpUtil.extraerInt(body, "compatibilidad", 80);

                    if (idSolicitante <= 0 || idDestino <= 0) {
                        HttpUtil.enviarJson(exchange, 400, JsonUtil.errorJson("Faltan idSolicitante o idDestino"));
                        return;
                    }

                    boolean ok = matchDAO.registrarOActualizarMatch(idSolicitante, idDestino, compat);
                    if (ok) {
                        HttpUtil.enviarJson(exchange, 200, "{\"mensaje\":\"Solicitud de estudio enviada\"}");
                    } else {
                        HttpUtil.enviarJson(exchange, 400, JsonUtil.errorJson("No se pudo registrar la solicitud"));
                    }
                } catch (Exception e) {
                    HttpUtil.enviarJson(exchange, 500, JsonUtil.errorJson("Error al enviar solicitud: " + e.getMessage()));
                }
                return;
            }

            if ("PUT".equalsIgnoreCase(method)) {
                try {
                    String body = HttpUtil.leerCuerpo(exchange.getRequestBody());
                    int usuarioA = HttpUtil.extraerInt(body, "usuarioA", 0);
                    int usuarioB = HttpUtil.extraerInt(body, "usuarioB", 0);
                    String estado = HttpUtil.extraerString(body, "estado", "");

                    if (usuarioA <= 0 || usuarioB <= 0 || estado.isBlank()) {
                        HttpUtil.enviarJson(exchange, 400, JsonUtil.errorJson("Datos incompletos para actualizar match"));
                        return;
                    }

                    boolean ok = matchDAO.actualizarEstadoMatch(usuarioA, usuarioB, estado);
                    if (ok) {
                        HttpUtil.enviarJson(exchange, 200, "{\"mensaje\":\"Estado de match actualizado a "
                                + HttpUtil.escaparJson(estado.toUpperCase(Locale.ROOT)) + "\"}");
                    } else {
                        HttpUtil.enviarJson(exchange, 404, JsonUtil.errorJson("No se encontro el match"));
                    }
                } catch (Exception e) {
                    HttpUtil.enviarJson(exchange, 500, JsonUtil.errorJson("Error al actualizar match: " + e.getMessage()));
                }
                return;
            }

            if ("DELETE".equalsIgnoreCase(method)) {
                try {
                    String body = HttpUtil.leerCuerpo(exchange.getRequestBody());
                    int idSolicitante = HttpUtil.extraerInt(body, "idSolicitante", 0);
                    int idDestino = HttpUtil.extraerInt(body, "idDestino", 0);

                    if (idSolicitante <= 0 || idDestino <= 0) {
                        HttpUtil.enviarJson(exchange, 400, JsonUtil.errorJson("Faltan idSolicitante o idDestino para cancelar"));
                        return;
                    }

                    boolean ok = matchDAO.cancelarSolicitud(idSolicitante, idDestino);
                    if (ok) {
                        HttpUtil.enviarJson(exchange, 200, "{\"mensaje\":\"Solicitud cancelada\"}");
                    } else {
                        HttpUtil.enviarJson(exchange, 404, JsonUtil.errorJson("No hay solicitud pendiente para cancelar"));
                    }
                } catch (Exception e) {
                    HttpUtil.enviarJson(exchange, 500, JsonUtil.errorJson("Error al cancelar solicitud: " + e.getMessage()));
                }
                return;
            }

            HttpUtil.enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido"));
        };
    }
}