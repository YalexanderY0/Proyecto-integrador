package controller;

import com.sun.net.httpserver.HttpHandler;
import config.DatabaseConfig;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Locale;
import model.Usuario;
import service.UsuarioService;
import util.HttpUtil;
import util.JsonUtil;

public class UsuarioController {

    public HttpHandler perfilHandler() {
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

                String sql = "SELECT carrera, semestre, biografia FROM PERFIL_ACADEMICO WHERE id_usuario = ?";
                try (Connection conn = DatabaseConfig.getConnection();
                        PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setInt(1, idUsuario);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            String carrera = HttpUtil.escaparJson(rs.getString("carrera"));
                            int semestre = rs.getInt("semestre");
                            String bio = HttpUtil.escaparJson(
                                    rs.getString("biografia") == null ? "" : rs.getString("biografia"));
                            HttpUtil.enviarJson(exchange, 200, String.format(Locale.ROOT,
                                    "{\"idUsuario\":%d,\"carrera\":\"%s\",\"semestre\":%d,\"biografia\":\"%s\"}",
                                    idUsuario, carrera, semestre, bio));
                        } else {
                            HttpUtil.enviarJson(exchange, 200,
                                    "{\"idUsuario\":" + idUsuario
                                            + ",\"carrera\":\"\",\"semestre\":1,\"biografia\":\"\"}");
                        }
                    }
                } catch (Exception e) {
                    HttpUtil.enviarJson(exchange, 500, JsonUtil.errorJson("Error al consultar perfil: " + e.getMessage()));
                }
                return;
            }

            if ("PUT".equalsIgnoreCase(method)) {
                String body = HttpUtil.leerCuerpo(exchange.getRequestBody());
                int idUsuario = HttpUtil.extraerInt(body, "idUsuario", 0);
                String carrera = HttpUtil.extraerString(body, "carrera", "");
                int semestre = HttpUtil.extraerInt(body, "semestre", 1);
                String biografia = HttpUtil.extraerString(body, "biografia", "");

                if (idUsuario <= 0 || carrera.isBlank()) {
                    HttpUtil.enviarJson(exchange, 400, JsonUtil.errorJson("idUsuario y carrera son obligatorios"));
                    return;
                }

                String upsertSql = "INSERT INTO PERFIL_ACADEMICO (id_usuario, carrera, semestre, biografia) "
                        + "VALUES (?, ?, ?, ?) "
                        + "ON DUPLICATE KEY UPDATE "
                        + "carrera = VALUES(carrera), "
                        + "semestre = VALUES(semestre), "
                        + "biografia = VALUES(biografia)";

                try (Connection conn = DatabaseConfig.getConnection();
                        PreparedStatement ps = conn.prepareStatement(upsertSql)) {
                    ps.setInt(1, idUsuario);
                    ps.setString(2, carrera);
                    ps.setInt(3, semestre);
                    ps.setString(4, biografia);
                    ps.executeUpdate();
                    HttpUtil.enviarJson(exchange, 200, "{\"mensaje\":\"Perfil guardado correctamente\"}");
                } catch (Exception e) {
                    HttpUtil.enviarJson(exchange, 500, JsonUtil.errorJson("Error al guardar perfil: " + e.getMessage()));
                }
                return;
            }

            HttpUtil.enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido"));
        };
    }

    public HttpHandler adminUsuariosHandler() {
        return exchange -> {
            if (HttpUtil.manejarPreflight(exchange)) {
                return;
            }
            String method = exchange.getRequestMethod();

            if ("GET".equalsIgnoreCase(method)) {
                String sql = "SELECT id_usuario, id_rol, nombre, correo_inst, activo, puntos, nivel "
                        + "FROM USUARIO ORDER BY id_usuario DESC";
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
                                "{\"idUsuario\":%d,\"idRol\":%d,\"nombre\":\"%s\",\"correoInst\":\"%s\",\"activo\":%d,\"puntos\":%d,\"nivel\":%d}",
                                rs.getInt("id_usuario"),
                                rs.getInt("id_rol"),
                                HttpUtil.escaparJson(rs.getString("nombre")),
                                HttpUtil.escaparJson(rs.getString("correo_inst")),
                                rs.getInt("activo"),
                                rs.getInt("puntos"),
                                rs.getInt("nivel")));
                    }
                    sb.append("]");
                    HttpUtil.enviarJson(exchange, 200, sb.toString());
                } catch (Exception e) {
                    HttpUtil.enviarJson(exchange, 500, JsonUtil.errorJson("Error al listar usuarios: " + e.getMessage()));
                }
                return;
            }

            if ("POST".equalsIgnoreCase(method)) {
                try {
                    String body = HttpUtil.leerCuerpo(exchange.getRequestBody());
                    String correo = HttpUtil.extraerString(body, "correoInst", "").trim().toLowerCase(Locale.ROOT);
                    if (correo.isEmpty()) {
                        correo = HttpUtil.extraerString(body, "correo", "").trim().toLowerCase(Locale.ROOT);
                    }
                    String nombre = HttpUtil.extraerString(body, "nombre", "").trim();
                    if (nombre.isEmpty() && correo.contains("@")) {
                        nombre = correo.substring(0, correo.indexOf("@"));
                    }
                    String claveInput = HttpUtil.extraerString(body, "clave", "");
                    if (claveInput.isEmpty()) {
                        claveInput = HttpUtil.extraerString(body, "password", "");
                    }
                    boolean tieneClaveNueva = !claveInput.isEmpty();
                    String claveFinal = tieneClaveNueva ? claveInput : "123456";

                    int idRol = HttpUtil.extraerInt(body, "idRol", 1);
                    String estadoStr = HttpUtil.extraerString(body, "estado", "ACTIVO").toUpperCase(Locale.ROOT);
                    int activo = HttpUtil.extraerInt(body, "activo", "INACTIVO".equals(estadoStr) ? 0 : 1);

                    if (correo.isEmpty()) {
                        HttpUtil.enviarJson(exchange, 400, JsonUtil.errorJson("El correo institucional es obligatorio"));
                        return;
                    }
                    if (!Usuario.esCorreoInstitucionalValido(correo)) {
                        HttpUtil.enviarJson(exchange, 400,
                                JsonUtil.errorJson("El correo debe ser institucional (@uniajc.edu.co)"));
                        return;
                    }
                    if (claveFinal.length() < 6) {
                        HttpUtil.enviarJson(exchange, 400, JsonUtil.errorJson("La clave debe tener al menos 6 caracteres"));
                        return;
                    }

                    String checkSql = "SELECT id_usuario FROM USUARIO WHERE correo_inst = ?";
                    try (Connection conn = DatabaseConfig.getConnection();
                            PreparedStatement psCheck = conn.prepareStatement(checkSql)) {
                        psCheck.setString(1, correo);
                        try (ResultSet rs = psCheck.executeQuery()) {
                            if (rs.next()) {
                                int idExistente = rs.getInt("id_usuario");
                                String updSql = tieneClaveNueva
                                        ? "UPDATE USUARIO SET id_rol = ?, activo = ?, nombre = CASE WHEN ? <> '' THEN ? ELSE nombre END, contrasena_hash = ? WHERE id_usuario = ?"
                                        : "UPDATE USUARIO SET id_rol = ?, activo = ?, nombre = CASE WHEN ? <> '' THEN ? ELSE nombre END WHERE id_usuario = ?";
                                try (PreparedStatement psUpd = conn.prepareStatement(updSql)) {
                                    psUpd.setInt(1, idRol);
                                    psUpd.setInt(2, activo);
                                    psUpd.setString(3, nombre);
                                    psUpd.setString(4, nombre);
                                    if (tieneClaveNueva) {
                                        psUpd.setString(5, UsuarioService.generarHash(claveFinal));
                                        psUpd.setInt(6, idExistente);
                                    } else {
                                        psUpd.setInt(5, idExistente);
                                    }
                                    psUpd.executeUpdate();
                                }
                                HttpUtil.enviarJson(exchange, 200,
                                        "{\"mensaje\":\"Usuario actualizado en la base de datos\",\"claveAsignada\":\""
                                                + HttpUtil.escaparJson(claveFinal) + "\"}");
                                return;
                            }
                        }

                        String insSql = "INSERT INTO USUARIO (id_rol, nombre, correo_inst, contrasena_hash, puntos, nivel, activo) "
                                + "VALUES (?, ?, ?, ?, 0, 1, ?)";
                        int nuevoId = 0;
                        try (PreparedStatement psIns = conn.prepareStatement(insSql, Statement.RETURN_GENERATED_KEYS)) {
                            psIns.setInt(1, idRol);
                            psIns.setString(2, nombre.isEmpty() ? correo : nombre);
                            psIns.setString(3, correo);
                            psIns.setString(4, UsuarioService.generarHash(claveFinal));
                            psIns.setInt(5, activo);
                            psIns.executeUpdate();

                            try (ResultSet keys = psIns.getGeneratedKeys()) {
                                if (keys.next()) {
                                    nuevoId = keys.getInt(1);
                                }
                            }
                        }

                        if (nuevoId > 0) {
                            String insertPerfilSql = "INSERT INTO PERFIL_ACADEMICO (id_usuario, carrera, semestre, biografia) "
                                    + "VALUES (?, 'Sin carrera registrada', 1, '') "
                                    + "ON DUPLICATE KEY UPDATE id_usuario = id_usuario";
                            try (PreparedStatement psPerfil = conn.prepareStatement(insertPerfilSql)) {
                                psPerfil.setInt(1, nuevoId);
                                psPerfil.executeUpdate();
                            }
                        }

                        HttpUtil.enviarJson(exchange, 200,
                                "{\"mensaje\":\"Usuario creado en la base de datos. Clave: "
                                        + HttpUtil.escaparJson(claveFinal) + "\",\"idUsuario\":" + nuevoId + "}");
                    }
                } catch (Exception e) {
                    HttpUtil.enviarJson(exchange, 500, JsonUtil.errorJson("Error al guardar usuario: " + e.getMessage()));
                }
                return;
            }

            if ("PUT".equalsIgnoreCase(method)) {
                try {
                    String body = HttpUtil.leerCuerpo(exchange.getRequestBody());
                    int idUsuario = HttpUtil.extraerInt(body, "idUsuario", 0);
                    String correo = HttpUtil.extraerString(body, "correoInst", "").trim();
                    int activo = HttpUtil.extraerInt(body, "activo", 1);
                    int idRol = HttpUtil.extraerInt(body, "idRol", 0);

                    String sql = idUsuario > 0
                            ? "UPDATE USUARIO SET activo = ?" + (idRol > 0 ? ", id_rol = ?" : "")
                                    + " WHERE id_usuario = ?"
                            : "UPDATE USUARIO SET activo = ?" + (idRol > 0 ? ", id_rol = ?" : "")
                                    + " WHERE correo_inst = ?";

                    try (Connection conn = DatabaseConfig.getConnection();
                            PreparedStatement ps = conn.prepareStatement(sql)) {
                        int idx = 1;
                        ps.setInt(idx++, activo);
                        if (idRol > 0) {
                            ps.setInt(idx++, idRol);
                        }
                        if (idUsuario > 0) {
                            ps.setInt(idx, idUsuario);
                        } else if (!correo.isEmpty()) {
                            ps.setString(idx, correo);
                        } else {
                            HttpUtil.enviarJson(exchange, 400, JsonUtil.errorJson("Falta idUsuario o correoInst"));
                            return;
                        }
                        int filas = ps.executeUpdate();
                        if (filas > 0) {
                            HttpUtil.enviarJson(exchange, 200, "{\"mensaje\":\"Estado de usuario actualizado\"}");
                        } else {
                            HttpUtil.enviarJson(exchange, 404, JsonUtil.errorJson("Usuario no encontrado"));
                        }
                    }
                } catch (Exception e) {
                    HttpUtil.enviarJson(exchange, 500, JsonUtil.errorJson("Error al actualizar estado: " + e.getMessage()));
                }
                return;
            }

            if ("DELETE".equalsIgnoreCase(method)) {
                int idUsuario = HttpUtil.obtenerParametroInt(exchange, "idUsuario");
                if (idUsuario <= 0) {
                    String body = HttpUtil.leerCuerpo(exchange.getRequestBody());
                    idUsuario = HttpUtil.extraerInt(body, "idUsuario", 0);
                }
                if (idUsuario <= 0) {
                    HttpUtil.enviarJson(exchange, 400, JsonUtil.errorJson("Falta idUsuario valido para borrar"));
                    return;
                }

                try (Connection conn = DatabaseConfig.getConnection()) {
                    conn.setAutoCommit(false);
                    try {
                        try (PreparedStatement psCal = conn.prepareStatement(
                                "DELETE FROM CALIFICACION WHERE id_evaluado = ? OR id_evaluador = ?")) {
                            psCal.setInt(1, idUsuario);
                            psCal.setInt(2, idUsuario);
                            psCal.executeUpdate();
                        }
                        try (PreparedStatement psMatch = conn.prepareStatement(
                                "DELETE FROM MATCH_COMPATIBILIDAD WHERE id_usuario_1 = ? OR id_usuario_2 = ? OR id_solicitante = ?")) {
                            psMatch.setInt(1, idUsuario);
                            psMatch.setInt(2, idUsuario);
                            psMatch.setInt(3, idUsuario);
                            psMatch.executeUpdate();
                        }
                        try (PreparedStatement psMiembro = conn.prepareStatement(
                                "DELETE FROM MIEMBRO_GRUPO WHERE id_usuario = ?")) {
                            psMiembro.setInt(1, idUsuario);
                            psMiembro.executeUpdate();
                        }
                        try (PreparedStatement psMsg = conn.prepareStatement(
                                "DELETE FROM MENSAJE WHERE id_emisor = ? OR id_receptor = ?")) {
                            psMsg.setInt(1, idUsuario);
                            psMsg.setInt(2, idUsuario);
                            psMsg.executeUpdate();
                        }
                        try (PreparedStatement psPerfil = conn.prepareStatement(
                                "DELETE FROM PERFIL_ACADEMICO WHERE id_usuario = ?")) {
                            psPerfil.setInt(1, idUsuario);
                            psPerfil.executeUpdate();
                        }

                        int filas;
                        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM USUARIO WHERE id_usuario = ?")) {
                            ps.setInt(1, idUsuario);
                            filas = ps.executeUpdate();
                        }

                        conn.commit();

                        if (filas > 0) {
                            HttpUtil.enviarJson(exchange, 200,
                                    "{\"mensaje\":\"Usuario y sus registros asociados eliminados de la base de datos\"}");
                        } else {
                            HttpUtil.enviarJson(exchange, 404, JsonUtil.errorJson("Usuario no encontrado"));
                        }
                    } catch (Exception ex) {
                        conn.rollback();
                        throw ex;
                    } finally {
                        conn.setAutoCommit(true);
                    }
                } catch (Exception e) {
                    HttpUtil.enviarJson(exchange, 500, JsonUtil.errorJson("No se pudo borrar el usuario: " + e.getMessage()));
                }
                return;
            }

            HttpUtil.enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido"));
        };
    }
}