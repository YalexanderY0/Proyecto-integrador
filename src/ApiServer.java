import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Locale;

public class ApiServer {

    public static void main(String[] args) throws IOException {
        int puerto = 8080;
        UsuarioDAO usuarioDAO = new UsuarioDAO();
        UsuarioService usuarioService = new UsuarioService(usuarioDAO);
        MatchDAO matchDAO = new MatchDAO();
        GamificacionService gamificacionService = new GamificacionService();

        HttpServer server = HttpServer.create(new InetSocketAddress(puerto), 0);

        server.createContext("/api/login", exchange -> {
            agregarCors(exchange);

            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                exchange.close();
                return;
            }

            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido. Usa POST"));
                return;
            }

            try {
                String body = leerCuerpo(exchange.getRequestBody());
                String correo = JsonUtil.extraerCampo(body, "correo");
                if (correo == null) {
                    correo = JsonUtil.extraerCampo(body, "correoInst");
                }
                String clave = JsonUtil.extraerCampo(body, "clave");
                if (clave == null) {
                    clave = JsonUtil.extraerCampo(body, "password");
                }

                UsuarioDTO dto = usuarioService.login(correo, clave);
                enviarJson(exchange, 200, JsonUtil.usuarioDtoAJson(dto));
            } catch (IllegalArgumentException e) {
                enviarJson(exchange, 400, JsonUtil.errorJson(e.getMessage()));
            } catch (SQLException e) {
                enviarJson(exchange, 500, JsonUtil.errorJson("Error en base de datos: " + e.getMessage()));
            } catch (Exception e) {
                enviarJson(exchange, 500, JsonUtil.errorJson("Error interno: " + e.getMessage()));
            }
        });

        server.createContext("/api/perfil", exchange -> {
            agregarCors(exchange);

            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            String method = exchange.getRequestMethod();

            if ("GET".equalsIgnoreCase(method)) {
                String query = exchange.getRequestURI().getQuery();
                int idUsuario = obtenerIdUsuarioDeQuery(query);
                if (idUsuario <= 0) {
                    enviarJson(exchange, 400, JsonUtil.errorJson("Falta idUsuario valido"));
                    return;
                }

                String sql = "SELECT carrera, semestre, biografia FROM PERFIL_ACADEMICO WHERE id_usuario = ?";
                try (Connection conn = DatabaseConfig.getConnection();
                        PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setInt(1, idUsuario);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            String carrera = escaparJson(rs.getString("carrera"));
                            int semestre = rs.getInt("semestre");
                            String bio = escaparJson(
                                    rs.getString("biografia") == null ? "" : rs.getString("biografia"));
                            String json = String.format(
                                    "{\"idUsuario\":%d,\"carrera\":\"%s\",\"semestre\":%d,\"biografia\":\"%s\"}",
                                    idUsuario, carrera, semestre, bio);
                            enviarJson(exchange, 200, json);
                        } else {
                            enviarJson(exchange, 200,
                                    "{\"idUsuario\":" + idUsuario
                                            + ",\"carrera\":\"\",\"semestre\":1,\"biografia\":\"\"}");
                        }
                    }
                } catch (Exception e) {
                    enviarJson(exchange, 500, JsonUtil.errorJson("Error al consultar perfil: " + e.getMessage()));
                }
                return;
            }

            if ("PUT".equalsIgnoreCase(method)) {
                String body = leerCuerpo(exchange.getRequestBody());
                int idUsuario = extraerInt(body, "idUsuario", 0);
                String carrera = extraerString(body, "carrera", "");
                int semestre = extraerInt(body, "semestre", 1);
                String biografia = extraerString(body, "biografia", "");

                if (idUsuario <= 0 || carrera.isBlank()) {
                    enviarJson(exchange, 400, JsonUtil.errorJson("idUsuario y carrera son obligatorios"));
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
                    enviarJson(exchange, 200, "{\"mensaje\":\"Perfil guardado correctamente\"}");
                } catch (Exception e) {
                    enviarJson(exchange, 500, JsonUtil.errorJson("Error al guardar perfil: " + e.getMessage()));
                }
                return;
            }

            enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido"));
        });

        server.createContext("/api/matches", exchange -> {
            agregarCors(exchange);

            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            String method = exchange.getRequestMethod();

            if ("GET".equalsIgnoreCase(method)) {
                String query = exchange.getRequestURI().getQuery();
                int idUsuario = obtenerIdUsuarioDeQuery(query);
                if (idUsuario <= 0) {
                    enviarJson(exchange, 400, JsonUtil.errorJson("Falta idUsuario valido"));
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
                            if (!primero)
                                sb.append(",");
                            primero = false;

                            int idCandidato = rs.getInt("id_usuario");
                            String nombre = escaparJson(rs.getString("nombre"));
                            String correo = escaparJson(rs.getString("correo_inst"));
                            int puntos = rs.getInt("puntos");
                            int nivel = rs.getInt("nivel");
                            String carrera = escaparJson(rs.getString("carrera"));
                            int semestre = rs.getInt("semestre");
                            String bio = escaparJson(rs.getString("biografia"));
                            String estadoMatch = escaparJson(rs.getString("estado_match"));
                            int idSolicitante = rs.getInt("id_solicitante");
                            double compatibilidad = rs.getDouble("compatibilidad");

                            sb.append(String.format(Locale.US,
                                    "{\"idUsuario\":%d,\"nombre\":\"%s\",\"correoInst\":\"%s\",\"puntos\":%d,\"nivel\":%d,\"carrera\":\"%s\",\"semestre\":%d,\"biografia\":\"%s\",\"estadoMatch\":\"%s\",\"idSolicitante\":%d,\"compatibilidad\":%.1f}",
                                    idCandidato, nombre, correo, puntos, nivel, carrera, semestre, bio, estadoMatch,
                                    idSolicitante, compatibilidad));
                        }
                        sb.append("]");
                        enviarJson(exchange, 200, sb.toString());
                    }
                } catch (Exception e) {
                    enviarJson(exchange, 500,
                            JsonUtil.errorJson("Error al consultar compatibilidades: " + e.getMessage()));
                }
                return;
            }

            if ("POST".equalsIgnoreCase(method)) {
                try {
                    String body = leerCuerpo(exchange.getRequestBody());
                    int idSolicitante = extraerInt(body, "idSolicitante", 0);
                    int idDestino = extraerInt(body, "idDestino", 0);
                    int compat = extraerInt(body, "compatibilidad", 80);

                    if (idSolicitante <= 0 || idDestino <= 0) {
                        enviarJson(exchange, 400, JsonUtil.errorJson("Faltan idSolicitante o idDestino"));
                        return;
                    }

                    boolean ok = matchDAO.registrarOActualizarMatch(idSolicitante, idDestino, compat);
                    if (ok) {
                        enviarJson(exchange, 200, "{\"mensaje\":\"Solicitud de estudio enviada\"}");
                    } else {
                        enviarJson(exchange, 400, JsonUtil.errorJson("No se pudo registrar la solicitud"));
                    }
                } catch (Exception e) {
                    enviarJson(exchange, 500, JsonUtil.errorJson("Error al enviar solicitud: " + e.getMessage()));
                }
                return;
            }

            if ("PUT".equalsIgnoreCase(method)) {
                try {
                    String body = leerCuerpo(exchange.getRequestBody());
                    int usuarioA = extraerInt(body, "usuarioA", 0);
                    int usuarioB = extraerInt(body, "usuarioB", 0);
                    String estado = extraerString(body, "estado", "");

                    if (usuarioA <= 0 || usuarioB <= 0 || estado.isBlank()) {
                        enviarJson(exchange, 400, JsonUtil.errorJson("Datos incompletos para actualizar match"));
                        return;
                    }

                    boolean ok = matchDAO.actualizarEstadoMatch(usuarioA, usuarioB, estado);
                    if (ok) {
                        enviarJson(exchange, 200, "{\"mensaje\":\"Estado de match actualizado a "
                                + escaparJson(estado.toUpperCase()) + "\"}");
                    } else {
                        enviarJson(exchange, 404, JsonUtil.errorJson("No se encontro el match"));
                    }
                } catch (Exception e) {
                    enviarJson(exchange, 500, JsonUtil.errorJson("Error al actualizar match: " + e.getMessage()));
                }
                return;
            }

            enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido"));
        });

        server.createContext("/api/grupos", exchange -> {
            agregarCors(exchange);

            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            String method = exchange.getRequestMethod();

            if ("GET".equalsIgnoreCase(method)) {
                String query = exchange.getRequestURI().getQuery();
                int idUsuario = obtenerIdUsuarioDeQuery(query);

                String sql = "SELECT g.id_grupo, g.nombre_grupo, g.cupo_maximo, g.estado, "
                        + "a.nombre_materia, u.nombre AS nombre_lider, "
                        + "COUNT(mg_all.id_usuario) AS integrantes, "
                        + "MAX(CASE WHEN mg_user.id_usuario = ? THEN 1 ELSE 0 END) AS es_miembro "
                        + "FROM GRUPO_ESTUDIO g "
                        + "JOIN ASIGNATURA a ON a.id_asignatura = g.id_asignatura "
                        + "JOIN USUARIO u ON u.id_usuario = g.id_lider "
                        + "LEFT JOIN MIEMBRO_GRUPO mg_all ON mg_all.id_grupo = g.id_grupo "
                        + "LEFT JOIN MIEMBRO_GRUPO mg_user ON mg_user.id_grupo = g.id_grupo AND mg_user.id_usuario = ? "
                        + "GROUP BY g.id_grupo, g.nombre_grupo, g.cupo_maximo, g.estado, a.nombre_materia, u.nombre "
                        + "ORDER BY g.id_grupo DESC";

                try (Connection conn = DatabaseConfig.getConnection();
                        PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setInt(1, idUsuario);
                    ps.setInt(2, idUsuario);
                    try (ResultSet rs = ps.executeQuery()) {
                        StringBuilder sb = new StringBuilder("[");
                        boolean primero = true;
                        while (rs.next()) {
                            if (!primero)
                                sb.append(",");
                            primero = false;

                            sb.append(String.format(
                                    "{\"idGrupo\":%d,\"nombreGrupo\":\"%s\",\"cupoMaximo\":%d,\"estado\":\"%s\",\"materia\":\"%s\",\"lider\":\"%s\",\"integrantes\":%d,\"esMiembro\":%s}",
                                    rs.getInt("id_grupo"),
                                    escaparJson(rs.getString("nombre_grupo")),
                                    rs.getInt("cupo_maximo"),
                                    escaparJson(rs.getString("estado")),
                                    escaparJson(rs.getString("nombre_materia")),
                                    escaparJson(rs.getString("nombre_lider")),
                                    rs.getInt("integrantes"),
                                    rs.getInt("es_miembro") == 1 ? "true" : "false"));
                        }
                        sb.append("]");
                        enviarJson(exchange, 200, sb.toString());
                    }
                } catch (Exception e) {
                    enviarJson(exchange, 500, JsonUtil.errorJson("Error al listar grupos: " + e.getMessage()));
                }
                return;
            }

            if ("POST".equalsIgnoreCase(method)) {
                try {
                    String body = leerCuerpo(exchange.getRequestBody());
                    int idLider = extraerInt(body, "idLider", 0);
                    int idAsignatura = extraerInt(body, "idAsignatura", 1);
                    String nombreGrupo = extraerString(body, "nombreGrupo", "").trim();
                    int cupoMaximo = extraerInt(body, "cupoMaximo", 5);

                    if (idLider <= 0 || nombreGrupo.isEmpty()) {
                        enviarJson(exchange, 400, JsonUtil.errorJson("idLider y nombreGrupo son obligatorios"));
                        return;
                    }

                    String insertGrupo = "INSERT INTO GRUPO_ESTUDIO (id_asignatura, id_lider, nombre_grupo, cupo_maximo) VALUES (?, ?, ?, ?)";
                    try (Connection conn = DatabaseConfig.getConnection();
                            PreparedStatement ps = conn.prepareStatement(insertGrupo,
                                    Statement.RETURN_GENERATED_KEYS)) {
                        ps.setInt(1, idAsignatura);
                        ps.setInt(2, idLider);
                        ps.setString(3, nombreGrupo);
                        ps.setInt(4, cupoMaximo);
                        ps.executeUpdate();

                        try (ResultSet keys = ps.getGeneratedKeys()) {
                            if (keys.next()) {
                                int idNuevoGrupo = keys.getInt(1);
                                try (PreparedStatement psMiembro = conn.prepareStatement(
                                        "INSERT IGNORE INTO MIEMBRO_GRUPO (id_grupo, id_usuario) VALUES (?, ?)")) {
                                    psMiembro.setInt(1, idNuevoGrupo);
                                    psMiembro.setInt(2, idLider);
                                    psMiembro.executeUpdate();
                                }
                            }
                        }
                        enviarJson(exchange, 200, "{\"mensaje\":\"Grupo creado correctamente\"}");
                    }
                } catch (Exception e) {
                    enviarJson(exchange, 500, JsonUtil.errorJson("Error al crear grupo: " + e.getMessage()));
                }
                return;
            }

            if ("PUT".equalsIgnoreCase(method)) {
                try {
                    String body = leerCuerpo(exchange.getRequestBody());
                    int idGrupo = extraerInt(body, "idGrupo", 0);
                    int idUsuario = extraerInt(body, "idUsuario", 0);

                    if (idGrupo <= 0 || idUsuario <= 0) {
                        enviarJson(exchange, 400, JsonUtil.errorJson("Faltan idGrupo o idUsuario"));
                        return;
                    }

                    try (Connection conn = DatabaseConfig.getConnection();
                            PreparedStatement ps = conn.prepareStatement(
                                    "INSERT IGNORE INTO MIEMBRO_GRUPO (id_grupo, id_usuario) VALUES (?, ?)")) {
                        ps.setInt(1, idGrupo);
                        ps.setInt(2, idUsuario);
                        ps.executeUpdate();
                        enviarJson(exchange, 200, "{\"mensaje\":\"Te uniste al grupo\"}");
                    }
                } catch (Exception e) {
                    enviarJson(exchange, 500, JsonUtil.errorJson("Error al unirse al grupo: " + e.getMessage()));
                }
                return;
            }

            enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido"));
        });

        server.createContext("/api/mensajes", exchange -> {
            agregarCors(exchange);

            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            String method = exchange.getRequestMethod();

            if ("GET".equalsIgnoreCase(method)) {
                String query = exchange.getRequestURI().getQuery();
                int idGrupo = 0;
                if (query != null && query.startsWith("idGrupo=")) {
                    try {
                        idGrupo = Integer.parseInt(query.substring("idGrupo=".length()).split("&")[0]);
                    } catch (NumberFormatException ignored) {
                        idGrupo = 0;
                    }
                }
                if (idGrupo <= 0) {
                    enviarJson(exchange, 400, JsonUtil.errorJson("Falta idGrupo valido"));
                    return;
                }

                String sql = "SELECT m.id_mensaje, m.id_emisor, u.nombre AS emisor, m.contenido, "
                        + "DATE_FORMAT(m.fecha_envio, '%Y-%m-%d %H:%i') AS fecha_envio "
                        + "FROM MENSAJE m "
                        + "JOIN USUARIO u ON u.id_usuario = m.id_emisor "
                        + "WHERE m.id_grupo = ? "
                        + "ORDER BY m.fecha_envio ASC, m.id_mensaje ASC";

                try (Connection conn = DatabaseConfig.getConnection();
                        PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setInt(1, idGrupo);
                    try (ResultSet rs = ps.executeQuery()) {
                        StringBuilder sb = new StringBuilder("[");
                        boolean primero = true;
                        while (rs.next()) {
                            if (!primero)
                                sb.append(",");
                            primero = false;

                            sb.append(String.format(
                                    "{\"idMensaje\":%d,\"idEmisor\":%d,\"emisor\":\"%s\",\"contenido\":\"%s\",\"fechaEnvio\":\"%s\"}",
                                    rs.getInt("id_mensaje"),
                                    rs.getInt("id_emisor"),
                                    escaparJson(rs.getString("emisor")),
                                    escaparJson(rs.getString("contenido")),
                                    escaparJson(rs.getString("fecha_envio"))));
                        }
                        sb.append("]");
                        enviarJson(exchange, 200, sb.toString());
                    }
                } catch (Exception e) {
                    enviarJson(exchange, 500, JsonUtil.errorJson("Error al cargar mensajes: " + e.getMessage()));
                }
                return;
            }

            if ("POST".equalsIgnoreCase(method)) {
                try {
                    String body = leerCuerpo(exchange.getRequestBody());
                    int idEmisor = extraerInt(body, "idEmisor", 0);
                    int idGrupo = extraerInt(body, "idGrupo", 0);
                    String contenido = extraerString(body, "contenido", "").trim();

                    if (idEmisor <= 0 || idGrupo <= 0 || contenido.isEmpty()) {
                        enviarJson(exchange, 400, JsonUtil.errorJson("idEmisor, idGrupo y contenido son obligatorios"));
                        return;
                    }

                    String sql = "INSERT INTO MENSAJE (id_emisor, id_receptor, id_grupo, contenido) VALUES (?, NULL, ?, ?)";
                    try (Connection conn = DatabaseConfig.getConnection();
                            PreparedStatement ps = conn.prepareStatement(sql)) {
                        ps.setInt(1, idEmisor);
                        ps.setInt(2, idGrupo);
                        ps.setString(3, contenido);
                        ps.executeUpdate();
                        enviarJson(exchange, 200, "{\"mensaje\":\"Mensaje enviado\"}");
                    }
                } catch (Exception e) {
                    enviarJson(exchange, 500, JsonUtil.errorJson("Error al enviar mensaje: " + e.getMessage()));
                }
                return;
            }

            enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido"));
        });

        server.createContext("/api/gamificacion/resumen", exchange -> {
            agregarCors(exchange);
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido"));
                return;
            }
            try {
                String query = exchange.getRequestURI().getQuery();
                int idUsuario = obtenerIdUsuarioDeQuery(query);
                if (idUsuario <= 0) {
                    enviarJson(exchange, 400, JsonUtil.errorJson("Falta idUsuario valido"));
                    return;
                }
                enviarJson(exchange, 200, gamificacionService.obtenerResumenJson(idUsuario));
            } catch (Exception e) {
                enviarJson(exchange, 500, JsonUtil.errorJson("Error al consultar resumen: " + e.getMessage()));
            }
        });

        server.createContext("/api/gamificacion/calificar", exchange -> {
            agregarCors(exchange);
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido"));
                return;
            }
            try {
                String body = leerCuerpo(exchange.getRequestBody());
                int idEvaluador = extraerInt(body, "idEvaluador", 0);
                int idEvaluado = extraerInt(body, "idEvaluado", 0);
                int puntaje = extraerInt(body, "puntaje", 0);
                String comentario = extraerString(body, "comentario", "").trim();

                int puntosActuales = gamificacionService.registrarCalificacion(
                        idEvaluador, idEvaluado, puntaje, comentario);
                String resumenJson = gamificacionService.obtenerResumenJson(idEvaluado);
                enviarJson(exchange, 200,
                        "{\"puntosActuales\":" + puntosActuales + ",\"resumen\":" + resumenJson + "}");
            } catch (IllegalArgumentException e) {
                enviarJson(exchange, 400, JsonUtil.errorJson(e.getMessage()));
            } catch (Exception e) {
                enviarJson(exchange, 500, JsonUtil.errorJson("Error al registrar calificacion: " + e.getMessage()));
            }
        });

        server.createContext("/api/gamificacion/ranking", exchange -> {
            agregarCors(exchange);
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido"));
                return;
            }
            try {
                enviarJson(exchange, 200, gamificacionService.obtenerRankingJson());
            } catch (Exception e) {
                enviarJson(exchange, 500, JsonUtil.errorJson("Error al consultar ranking: " + e.getMessage()));
            }
        });

        server.createContext("/api/admin/usuarios", exchange -> {
            agregarCors(exchange);
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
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
                        if (!primero)
                            sb.append(",");
                        primero = false;
                        sb.append(String.format(
                                "{\"idUsuario\":%d,\"idRol\":%d,\"nombre\":\"%s\",\"correoInst\":\"%s\",\"activo\":%d,\"puntos\":%d,\"nivel\":%d}",
                                rs.getInt("id_usuario"),
                                rs.getInt("id_rol"),
                                escaparJson(rs.getString("nombre")),
                                escaparJson(rs.getString("correo_inst")),
                                rs.getInt("activo"),
                                rs.getInt("puntos"),
                                rs.getInt("nivel")));
                    }
                    sb.append("]");
                    enviarJson(exchange, 200, sb.toString());
                } catch (Exception e) {
                    enviarJson(exchange, 500, JsonUtil.errorJson("Error al listar usuarios: " + e.getMessage()));
                }
                return;
            }

            if ("POST".equalsIgnoreCase(method)) {
                try {
                    String body = leerCuerpo(exchange.getRequestBody());
                    String correo = extraerString(body, "correoInst", "").trim();
                    if (correo.isEmpty()) {
                        correo = extraerString(body, "correo", "").trim();
                    }
                    String nombre = extraerString(body, "nombre", "").trim();
                    if (nombre.isEmpty() && correo.contains("@")) {
                        nombre = correo.substring(0, correo.indexOf("@"));
                    }
                    int idRol = extraerInt(body, "idRol", 1);
                    String estadoStr = extraerString(body, "estado", "ACTIVO").toUpperCase(Locale.ROOT);
                    int activo = extraerInt(body, "activo", "INACTIVO".equals(estadoStr) ? 0 : 1);

                    if (correo.isEmpty()) {
                        enviarJson(exchange, 400, JsonUtil.errorJson("El correo institucional es obligatorio"));
                        return;
                    }

                    String checkSql = "SELECT id_usuario FROM USUARIO WHERE correo_inst = ?";
                    try (Connection conn = DatabaseConfig.getConnection();
                            PreparedStatement psCheck = conn.prepareStatement(checkSql)) {
                        psCheck.setString(1, correo);
                        try (ResultSet rs = psCheck.executeQuery()) {
                            if (rs.next()) {
                                String updSql = "UPDATE USUARIO SET id_rol = ?, activo = ?, nombre = CASE WHEN ? <> '' THEN ? ELSE nombre END WHERE correo_inst = ?";
                                try (PreparedStatement psUpd = conn.prepareStatement(updSql)) {
                                    psUpd.setInt(1, idRol);
                                    psUpd.setInt(2, activo);
                                    psUpd.setString(3, nombre);
                                    psUpd.setString(4, nombre);
                                    psUpd.setString(5, correo);
                                    psUpd.executeUpdate();
                                }
                                enviarJson(exchange, 200, "{\"mensaje\":\"Usuario actualizado en la base de datos\"}");
                                return;
                            }
                        }

                        String insSql = "INSERT INTO USUARIO (id_rol, nombre, correo_inst, contrasena_hash, puntos, nivel, activo) "
                                + "VALUES (?, ?, ?, ?, 0, 1, ?)";
                        try (PreparedStatement psIns = conn.prepareStatement(insSql)) {
                            psIns.setInt(1, idRol);
                            psIns.setString(2, nombre.isEmpty() ? correo : nombre);
                            psIns.setString(3, correo);
                            psIns.setString(4, "123456");
                            psIns.setInt(5, activo);
                            psIns.executeUpdate();
                        }
                        enviarJson(exchange, 200, "{\"mensaje\":\"Usuario creado en la base de datos\"}");
                    }
                } catch (Exception e) {
                    enviarJson(exchange, 500, JsonUtil.errorJson("Error al guardar usuario: " + e.getMessage()));
                }
                return;
            }

            if ("PUT".equalsIgnoreCase(method)) {
                try {
                    String body = leerCuerpo(exchange.getRequestBody());
                    int idUsuario = extraerInt(body, "idUsuario", 0);
                    String correo = extraerString(body, "correoInst", "").trim();
                    int activo = extraerInt(body, "activo", 1);
                    int idRol = extraerInt(body, "idRol", 0);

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
                            enviarJson(exchange, 400, JsonUtil.errorJson("Falta idUsuario o correoInst"));
                            return;
                        }
                        int filas = ps.executeUpdate();
                        if (filas > 0) {
                            enviarJson(exchange, 200, "{\"mensaje\":\"Estado de usuario actualizado\"}");
                        } else {
                            enviarJson(exchange, 404, JsonUtil.errorJson("Usuario no encontrado"));
                        }
                    }
                } catch (Exception e) {
                    enviarJson(exchange, 500, JsonUtil.errorJson("Error al actualizar estado: " + e.getMessage()));
                }
                return;
            }

            if ("DELETE".equalsIgnoreCase(method)) {
                String query = exchange.getRequestURI().getQuery();
                int idUsuario = obtenerIdUsuarioDeQuery(query);
                if (idUsuario <= 0) {
                    String body = leerCuerpo(exchange.getRequestBody());
                    idUsuario = extraerInt(body, "idUsuario", 0);
                }
                if (idUsuario <= 0) {
                    enviarJson(exchange, 400, JsonUtil.errorJson("Falta idUsuario valido para borrar"));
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
                            enviarJson(exchange, 200,
                                    "{\"mensaje\":\"Usuario y sus registros asociados eliminados de la base de datos\"}");
                        } else {
                            enviarJson(exchange, 404, JsonUtil.errorJson("Usuario no encontrado"));
                        }
                    } catch (Exception ex) {
                        conn.rollback();
                        throw ex;
                    } finally {
                        conn.setAutoCommit(true);
                    }
                } catch (Exception e) {
                    enviarJson(exchange, 500, JsonUtil.errorJson("No se pudo borrar el usuario: " + e.getMessage()));
                }
                return;
            }

            enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido"));
        });

        server.createContext("/api/admin/asignaturas", exchange -> {
            agregarCors(exchange);
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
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
                        if (!primero)
                            sb.append(",");
                        primero = false;
                        sb.append(String.format(
                                "{\"idAsignatura\":%d,\"codigoMateria\":\"%s\",\"nombreMateria\":\"%s\",\"semestre\":%d,\"creditos\":%d}",
                                rs.getInt("id_asignatura"),
                                escaparJson(rs.getString("codigo_materia")),
                                escaparJson(rs.getString("nombre_materia")),
                                rs.getInt("semestre"),
                                rs.getInt("creditos")));
                    }
                    sb.append("]");
                    enviarJson(exchange, 200, sb.toString());
                } catch (Exception e) {
                    enviarJson(exchange, 500, JsonUtil.errorJson("Error al listar asignaturas: " + e.getMessage()));
                }
                return;
            }

            if ("POST".equalsIgnoreCase(method)) {
                try {
                    String body = leerCuerpo(exchange.getRequestBody());
                    String codigoMateria = extraerString(body, "codigoMateria", "").trim();
                    if (codigoMateria.isEmpty()) {
                        codigoMateria = extraerString(body, "codigo", "").trim();
                    }
                    String nombreMateria = extraerString(body, "nombreMateria", "").trim();
                    if (nombreMateria.isEmpty()) {
                        nombreMateria = extraerString(body, "nombre", "").trim();
                    }
                    int semestre = extraerInt(body, "semestre", 1);
                    int creditos = extraerInt(body, "creditos", 3);

                    if (codigoMateria.isEmpty() || nombreMateria.isEmpty()) {
                        enviarJson(exchange, 400, JsonUtil.errorJson("codigoMateria y nombreMateria son obligatorios"));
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
                    enviarJson(exchange, 200, "{\"mensaje\":\"Asignatura guardada en la base de datos\"}");
                } catch (Exception e) {
                    enviarJson(exchange, 500, JsonUtil.errorJson("Error al guardar asignatura: " + e.getMessage()));
                }
                return;
            }

            if ("DELETE".equalsIgnoreCase(method)) {
                String query = exchange.getRequestURI().getQuery();
                int idAsignatura = 0;
                if (query != null && !query.isBlank()) {
                    for (String par : query.split("&")) {
                        if (par.startsWith("idAsignatura=") || par.startsWith("id_asignatura=")) {
                            try {
                                idAsignatura = Integer.parseInt(par.split("=")[1].trim());
                            } catch (NumberFormatException ignored) {
                                idAsignatura = 0;
                            }
                        }
                    }
                }
                if (idAsignatura <= 0) {
                    String body = leerCuerpo(exchange.getRequestBody());
                    idAsignatura = extraerInt(body, "idAsignatura", 0);
                    if (idAsignatura <= 0) {
                        idAsignatura = extraerInt(body, "id_asignatura", 0);
                    }
                }
                if (idAsignatura <= 0) {
                    enviarJson(exchange, 400, JsonUtil.errorJson("Falta idAsignatura valido para borrar"));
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
                            enviarJson(exchange, 200, "{\"mensaje\":\"Asignatura eliminada de la base de datos\"}");
                        } else {
                            enviarJson(exchange, 404, JsonUtil.errorJson("Asignatura no encontrada"));
                        }
                    } catch (Exception ex) {
                        conn.rollback();
                        throw ex;
                    } finally {
                        conn.setAutoCommit(true);
                    }
                } catch (Exception e) {
                    enviarJson(exchange, 500, JsonUtil.errorJson("No se pudo borrar la asignatura: " + e.getMessage()));
                }
                return;
            }

            enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido"));
        });

        server.setExecutor(null);
        server.start();
        System.out.println("Servidor API corriendo en http://localhost:" + puerto);
        System.out.println("Endpoint listo: POST http://localhost:" + puerto + "/api/login");
        System.out.println("Endpoint listo: GET/PUT http://localhost:" + puerto + "/api/perfil");
        System.out.println("Endpoint listo: GET/POST/PUT http://localhost:" + puerto + "/api/matches");
        System.out.println("Endpoint listo: GET/POST/PUT http://localhost:" + puerto + "/api/grupos");
        System.out.println("Endpoint listo: GET/POST http://localhost:" + puerto + "/api/mensajes");
        System.out.println("Endpoint listo: GET http://localhost:" + puerto + "/api/gamificacion/resumen");
        System.out.println("Endpoint listo: POST http://localhost:" + puerto + "/api/gamificacion/calificar");
        System.out.println("Endpoint listo: GET http://localhost:" + puerto + "/api/gamificacion/ranking");
        System.out.println("Endpoint listo: GET/POST/PUT/DELETE http://localhost:" + puerto + "/api/admin/usuarios");
        System.out.println("Endpoint listo: GET/POST/DELETE http://localhost:" + puerto + "/api/admin/asignaturas");
    }

    private static int obtenerIdUsuarioDeQuery(String query) {
        if (query == null || query.isBlank()) {
            return 0;
        }
        for (String par : query.split("&")) {
            if (par.startsWith("idUsuario=")) {
                try {
                    return Integer.parseInt(par.substring("idUsuario=".length()).trim());
                } catch (NumberFormatException ignored) {
                    return 0;
                }
            }
        }
        return 0;
    }

    private static void agregarCors(HttpExchange exchange) {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, Authorization");
    }

    private static String leerCuerpo(InputStream is) throws IOException {
        return new String(is.readAllBytes(), StandardCharsets.UTF_8);
    }

    private static void enviarJson(HttpExchange exchange, int statusCode, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String escaparJson(String texto) {
        if (texto == null)
            return "";
        return texto
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    private static String extraerString(String json, String clave, String defecto) {
        if (json == null)
            return defecto;
        String patron = "\"" + clave + "\"";
        int idx = json.indexOf(patron);
        if (idx == -1)
            return defecto;
        int dosPuntos = json.indexOf(":", idx + patron.length());
        if (dosPuntos == -1)
            return defecto;
        int inicioComilla = json.indexOf("\"", dosPuntos + 1);
        if (inicioComilla == -1)
            return defecto;
        StringBuilder sb = new StringBuilder();
        for (int i = inicioComilla + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '\\' && i + 1 < json.length()) {
                char sig = json.charAt(++i);
                if (sig == 'n')
                    sb.append('\n');
                else if (sig == 'r')
                    sb.append('\r');
                else if (sig == 't')
                    sb.append('\t');
                else
                    sb.append(sig);
            } else if (c == '"') {
                break;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static int extraerInt(String json, String clave, int defecto) {
        if (json == null)
            return defecto;
        String patron = "\"" + clave + "\"";
        int idx = json.indexOf(patron);
        if (idx == -1)
            return defecto;
        int dosPuntos = json.indexOf(":", idx + patron.length());
        if (dosPuntos == -1)
            return defecto;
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
        if (inicio == i)
            return defecto;
        try {
            return Integer.parseInt(json.substring(inicio, i));
        } catch (NumberFormatException e) {
            return defecto;
        }
    }
}