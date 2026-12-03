package dao;

import config.DatabaseConfig;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import util.HttpUtil;

public class TutoriaDAO {

    public void asegurarTablaSolicitudTutoria() throws SQLException {
        String sql = """
            CREATE TABLE IF NOT EXISTS SOLICITUD_TUTORIA (
                id_solicitud INT AUTO_INCREMENT PRIMARY KEY,
                id_tutoria INT NOT NULL,
                id_estudiante INT NOT NULL,
                mensaje TEXT,
                estado VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE',
                creada_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            )
            """;
        try (Connection conn = DatabaseConfig.getConnection();
             Statement st = conn.createStatement()) {
            st.execute(sql);
        }
    }

    public int[] obtenerParticipantesSolicitud(int idSolicitud) throws SQLException {
        String sql = """
            SELECT s.id_estudiante, t.id_tutor
            FROM SOLICITUD_TUTORIA s
            INNER JOIN TUTORIA t ON t.id_tutoria = s.id_tutoria
            WHERE s.id_solicitud = ?
            """;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idSolicitud);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new int[] { rs.getInt("id_estudiante"), rs.getInt("id_tutor") };
                }
            }
        }
        return null;
    }

    public void crearTutoria(int idTutor, int idAsignatura, String tema, String fechaSesion,
                             String horaInicio, String lugar) throws SQLException {
        String sql = """
            INSERT INTO TUTORIA (id_tutor, id_asignatura, tema, fecha_sesion, hora_inicio, lugar)
            VALUES (?, ?, ?, ?, ?, ?)
            """;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idTutor);
            ps.setInt(2, idAsignatura);
            ps.setString(3, tema);
            ps.setString(4, fechaSesion);
            ps.setString(5, horaInicio);
            ps.setString(6, lugar);
            ps.executeUpdate();
        }
    }

    public String listarTutoriasJson(int idUsuario) throws SQLException {
        String sql = """
            SELECT t.id_tutoria, t.id_tutor, COALESCE(u.nombre, '') AS nombre_tutor,
                   t.id_asignatura, t.tema, t.fecha_sesion, t.hora_inicio, COALESCE(t.lugar, '') AS lugar
            FROM TUTORIA t
            LEFT JOIN USUARIO u ON u.id_usuario = t.id_tutor
            WHERE (? <= 0 OR t.id_tutor <> ?)
            ORDER BY t.id_tutoria DESC
            """;

        StringBuilder sb = new StringBuilder("[");
        boolean primero = true;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idUsuario);
            ps.setInt(2, idUsuario);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (!primero) sb.append(",");
                    primero = false;
                    sb.append("{")
                      .append("\"idTutoria\":").append(rs.getInt("id_tutoria")).append(",")
                      .append("\"idTutor\":").append(rs.getInt("id_tutor")).append(",")
                      .append("\"nombreTutor\":\"").append(HttpUtil.escaparJson(rs.getString("nombre_tutor"))).append("\",")
                      .append("\"idAsignatura\":").append(rs.getInt("id_asignatura")).append(",")
                      .append("\"tema\":\"").append(HttpUtil.escaparJson(rs.getString("tema"))).append("\",")
                      .append("\"fechaSesion\":\"").append(HttpUtil.escaparJson(String.valueOf(rs.getObject("fecha_sesion")))).append("\",")
                      .append("\"horaInicio\":\"").append(HttpUtil.escaparJson(String.valueOf(rs.getObject("hora_inicio")))).append("\",")
                      .append("\"lugar\":\"").append(HttpUtil.escaparJson(rs.getString("lugar"))).append("\"")
                      .append("}");
                }
            }
        }
        sb.append("]");
        return sb.toString();
    }

    public String crearSolicitud(int idTutoria, int idEstudiante, String mensaje) throws SQLException {
        String checkSql = "SELECT id_tutor FROM TUTORIA WHERE id_tutoria = ?";
        int idTutor = 0;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(checkSql)) {
            ps.setInt(1, idTutoria);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return "NOT_FOUND";
                }
                idTutor = rs.getInt("id_tutor");
            }
        }

        if (idTutor == idEstudiante) {
            return "SELF";
        }

        String insertSql = """
            INSERT INTO SOLICITUD_TUTORIA (id_tutoria, id_estudiante, mensaje, estado)
            VALUES (?, ?, ?, 'PENDIENTE')
            """;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(insertSql)) {
            ps.setInt(1, idTutoria);
            ps.setInt(2, idEstudiante);
            ps.setString(3, mensaje);
            ps.executeUpdate();
        }
        return "OK";
    }

    public String listarSolicitudesTutorJson(int idTutor) throws SQLException {
        String sql = """
            SELECT s.id_solicitud, s.id_tutoria, s.id_estudiante,
                   COALESCE(u.nombre, '') AS nombre_estudiante,
                   COALESCE(s.mensaje, '') AS mensaje, s.estado, t.tema
            FROM SOLICITUD_TUTORIA s
            INNER JOIN TUTORIA t ON t.id_tutoria = s.id_tutoria
            LEFT JOIN USUARIO u ON u.id_usuario = s.id_estudiante
            WHERE t.id_tutor = ?
            ORDER BY s.id_solicitud DESC
            """;

        StringBuilder sb = new StringBuilder("[");
        boolean primero = true;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idTutor);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (!primero) sb.append(",");
                    primero = false;
                    sb.append("{")
                      .append("\"idSolicitud\":").append(rs.getInt("id_solicitud")).append(",")
                      .append("\"idTutoria\":").append(rs.getInt("id_tutoria")).append(",")
                      .append("\"idEstudiante\":").append(rs.getInt("id_estudiante")).append(",")
                      .append("\"nombreEstudiante\":\"").append(HttpUtil.escaparJson(rs.getString("nombre_estudiante"))).append("\",")
                      .append("\"tema\":\"").append(HttpUtil.escaparJson(rs.getString("tema"))).append("\",")
                      .append("\"mensaje\":\"").append(HttpUtil.escaparJson(rs.getString("mensaje"))).append("\",")
                      .append("\"estado\":\"").append(HttpUtil.escaparJson(rs.getString("estado"))).append("\"")
                      .append("}");
                }
            }
        }
        sb.append("]");
        return sb.toString();
    }

    public String listarSolicitudesEstudianteJson(int idEstudiante) throws SQLException {
        String sql = """
            SELECT s.id_solicitud, s.id_tutoria, COALESCE(s.mensaje, '') AS mensaje,
                   s.estado, t.tema, t.fecha_sesion, t.hora_inicio
            FROM SOLICITUD_TUTORIA s
            INNER JOIN TUTORIA t ON t.id_tutoria = s.id_tutoria
            WHERE s.id_estudiante = ?
            ORDER BY s.id_solicitud DESC
            """;

        StringBuilder sb = new StringBuilder("[");
        boolean primero = true;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idEstudiante);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (!primero) sb.append(",");
                    primero = false;
                    sb.append("{")
                      .append("\"idSolicitud\":").append(rs.getInt("id_solicitud")).append(",")
                      .append("\"idTutoria\":").append(rs.getInt("id_tutoria")).append(",")
                      .append("\"tema\":\"").append(HttpUtil.escaparJson(rs.getString("tema"))).append("\",")
                      .append("\"fechaSesion\":\"").append(HttpUtil.escaparJson(String.valueOf(rs.getObject("fecha_sesion")))).append("\",")
                      .append("\"horaInicio\":\"").append(HttpUtil.escaparJson(String.valueOf(rs.getObject("hora_inicio")))).append("\",")
                      .append("\"mensaje\":\"").append(HttpUtil.escaparJson(rs.getString("mensaje"))).append("\",")
                      .append("\"estado\":\"").append(HttpUtil.escaparJson(rs.getString("estado"))).append("\"")
                      .append("}");
                }
            }
        }
        sb.append("]");
        return sb.toString();
    }

    public boolean actualizarEstadoSolicitud(int idSolicitud, String estado) throws SQLException {
        String sql = "UPDATE SOLICITUD_TUTORIA SET estado = ? WHERE id_solicitud = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, estado);
            ps.setInt(2, idSolicitud);
            return ps.executeUpdate() > 0;
        }
    }

    public String listarAdminTutoriasJson() throws SQLException {
        String sql = """
            SELECT t.id_tutoria, t.id_tutor, COALESCE(u.nombre, '') AS nombre_tutor,
                   t.tema, t.fecha_sesion, t.hora_inicio, COALESCE(t.lugar, '') AS lugar
            FROM TUTORIA t
            LEFT JOIN USUARIO u ON u.id_usuario = t.id_tutor
            ORDER BY t.id_tutoria DESC
            """;

        StringBuilder sb = new StringBuilder("[");
        boolean primero = true;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                if (!primero) sb.append(",");
                primero = false;
                sb.append("{")
                  .append("\"idTutoria\":").append(rs.getInt("id_tutoria")).append(",")
                  .append("\"idTutor\":").append(rs.getInt("id_tutor")).append(",")
                  .append("\"nombreTutor\":\"").append(HttpUtil.escaparJson(rs.getString("nombre_tutor"))).append("\",")
                  .append("\"tema\":\"").append(HttpUtil.escaparJson(rs.getString("tema"))).append("\",")
                  .append("\"fechaSesion\":\"").append(HttpUtil.escaparJson(String.valueOf(rs.getObject("fecha_sesion")))).append("\",")
                  .append("\"horaInicio\":\"").append(HttpUtil.escaparJson(String.valueOf(rs.getObject("hora_inicio")))).append("\",")
                  .append("\"lugar\":\"").append(HttpUtil.escaparJson(rs.getString("lugar"))).append("\"")
                  .append("}");
            }
        }
        sb.append("]");
        return sb.toString();
    }
}