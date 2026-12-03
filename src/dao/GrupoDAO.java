package dao;

import config.DatabaseConfig;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.Locale;
import util.HttpUtil;

public class GrupoDAO {

    public String listarGruposJson(int idUsuario) throws SQLException {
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
                    if (!primero) {
                        sb.append(",");
                    }
                    primero = false;
                    sb.append(String.format(
                            "{\"idGrupo\":%d,\"nombreGrupo\":\"%s\",\"cupoMaximo\":%d,\"estado\":\"%s\",\"nombreMateria\":\"%s\",\"lider\":\"%s\",\"integrantes\":%d,\"esMiembro\":%s}",
                            rs.getInt("id_grupo"),
                            HttpUtil.escaparJson(rs.getString("nombre_grupo")),
                            rs.getInt("cupo_maximo"),
                            HttpUtil.escaparJson(rs.getString("estado")),
                            HttpUtil.escaparJson(rs.getString("nombre_materia")),
                            HttpUtil.escaparJson(rs.getString("nombre_lider")),
                            rs.getInt("integrantes"),
                            rs.getInt("es_miembro") == 1 ? "true" : "false"));
                }
                sb.append("]");
                return sb.toString();
            }
        }
    }

    public void crearGrupo(int idLider, int idAsignatura, String nombreGrupo, int cupoMaximo) throws SQLException {
        String insertGrupo = "INSERT INTO GRUPO_ESTUDIO (id_asignatura, id_lider, nombre_grupo, cupo_maximo) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
                PreparedStatement ps = conn.prepareStatement(insertGrupo, Statement.RETURN_GENERATED_KEYS)) {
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
        }
    }

    public void unirUsuarioAGrupo(int idGrupo, int idUsuario) throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection();
                PreparedStatement ps = conn.prepareStatement(
                        "INSERT IGNORE INTO MIEMBRO_GRUPO (id_grupo, id_usuario) VALUES (?, ?)")) {
            ps.setInt(1, idGrupo);
            ps.setInt(2, idUsuario);
            ps.executeUpdate();
        }
    }

    public String listarMensajesGrupoJson(int idGrupo) throws SQLException {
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
                return formatearMensajes(rs);
            }
        }
    }

    public String listarMensajesPrivadosJson(int idUsuario, int idAmigo) throws SQLException {
        String sql = "SELECT m.id_mensaje, m.id_emisor, u.nombre AS emisor, m.contenido, "
                + "DATE_FORMAT(m.fecha_envio, '%Y-%m-%d %H:%i') AS fecha_envio "
                + "FROM MENSAJE m "
                + "JOIN USUARIO u ON u.id_usuario = m.id_emisor "
                + "WHERE m.id_grupo IS NULL "
                + "AND ((m.id_emisor = ? AND m.id_receptor = ?) OR (m.id_emisor = ? AND m.id_receptor = ?)) "
                + "ORDER BY m.fecha_envio ASC, m.id_mensaje ASC";

        try (Connection conn = DatabaseConfig.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idUsuario);
            ps.setInt(2, idAmigo);
            ps.setInt(3, idAmigo);
            ps.setInt(4, idUsuario);
            try (ResultSet rs = ps.executeQuery()) {
                return formatearMensajes(rs);
            }
        }
    }

    public void enviarMensaje(int idEmisor, int idReceptor, int idGrupo, String contenido) throws SQLException {
        String sql = "INSERT INTO MENSAJE (id_emisor, id_receptor, id_grupo, contenido) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idEmisor);
            if (idReceptor > 0) {
                ps.setInt(2, idReceptor);
            } else {
                ps.setNull(2, Types.INTEGER);
            }
            if (idGrupo > 0) {
                ps.setInt(3, idGrupo);
            } else {
                ps.setNull(3, Types.INTEGER);
            }
            ps.setString(4, contenido);
            ps.executeUpdate();
        }
    }

    private String formatearMensajes(ResultSet rs) throws SQLException {
        StringBuilder sb = new StringBuilder("[");
        boolean primero = true;
        while (rs.next()) {
            if (!primero) {
                sb.append(",");
            }
            primero = false;
            sb.append(String.format(Locale.ROOT,
                    "{\"idMensaje\":%d,\"idEmisor\":%d,\"emisor\":\"%s\",\"contenido\":\"%s\",\"fechaEnvio\":\"%s\"}",
                    rs.getInt("id_mensaje"),
                    rs.getInt("id_emisor"),
                    HttpUtil.escaparJson(rs.getString("emisor")),
                    HttpUtil.escaparJson(rs.getString("contenido")),
                    HttpUtil.escaparJson(rs.getString("fecha_envio"))));
        }
        sb.append("]");
        return sb.toString();
    }
}