import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class MatchDAO {

    public boolean registrarOActualizarMatch(int usuarioA, int usuarioB, double porcentajeCompatibilidad)
            throws SQLException {
        if (usuarioA == usuarioB) {
            throw new IllegalArgumentException("Un usuario no puede hacer match consigo mismo");
        }
        if (porcentajeCompatibilidad < 0 || porcentajeCompatibilidad > 100) {
            throw new IllegalArgumentException("La compatibilidad debe estar entre 0 y 100");
        }

        int idMenor = Math.min(usuarioA, usuarioB);
        int idMayor = Math.max(usuarioA, usuarioB);

        String sql = """
            INSERT INTO MATCH_COMPATIBILIDAD (
                id_usuario_1,
                id_usuario_2,
                id_solicitante,
                porcentaje_compatibilidad,
                estado
            )
            VALUES (?, ?, ?, ?, 'PENDIENTE')
            ON DUPLICATE KEY UPDATE
                porcentaje_compatibilidad = VALUES(porcentaje_compatibilidad)
            """;

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idMenor);
            ps.setInt(2, idMayor);
            ps.setInt(3, usuarioA);
            ps.setDouble(4, porcentajeCompatibilidad);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean actualizarEstadoMatch(int usuarioA, int usuarioB, String nuevoEstado)
            throws SQLException {
        if (usuarioA == usuarioB) {
            throw new IllegalArgumentException("Los IDs de usuario deben ser distintos");
        }

        int idMenor = Math.min(usuarioA, usuarioB);
        int idMayor = Math.max(usuarioA, usuarioB);

        String sql = """
            UPDATE MATCH_COMPATIBILIDAD
            SET estado = ?
            WHERE id_usuario_1 = ? AND id_usuario_2 = ?
            """;

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nuevoEstado.trim().toUpperCase());
            ps.setInt(2, idMenor);
            ps.setInt(3, idMayor);
            return ps.executeUpdate() > 0;
        }
    }

    public List<String> listarMatchesDeUsuario(int idUsuario) throws SQLException {
        String sql = """
            SELECT id_match, id_usuario_1, id_usuario_2, id_solicitante, porcentaje_compatibilidad, estado
            FROM MATCH_COMPATIBILIDAD
            WHERE id_usuario_1 = ? OR id_usuario_2 = ?
            ORDER BY porcentaje_compatibilidad DESC
            """;

        List<String> resultados = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idUsuario);
            ps.setInt(2, idUsuario);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultados.add(String.format(
                        "Match #%d | Usuarios (%d, %d) | Solicitante: %d | Compatibilidad: %.2f%% | Estado: %s",
                        rs.getInt("id_match"),
                        rs.getInt("id_usuario_1"),
                        rs.getInt("id_usuario_2"),
                        rs.getInt("id_solicitante"),
                        rs.getDouble("porcentaje_compatibilidad"),
                        rs.getString("estado")
                    ));
                }
            }
        }
        return resultados;
    }

    public List<String> listarMatchesPorEstado(int idUsuario, String estado) throws SQLException {
        String sql = """
            SELECT id_match, id_usuario_1, id_usuario_2, id_solicitante, porcentaje_compatibilidad, estado
            FROM MATCH_COMPATIBILIDAD
            WHERE (id_usuario_1 = ? OR id_usuario_2 = ?) AND estado = ?
            ORDER BY porcentaje_compatibilidad DESC
            """;

        List<String> resultados = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idUsuario);
            ps.setInt(2, idUsuario);
            ps.setString(3, estado.trim().toUpperCase());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultados.add(String.format(
                        "Match #%d | Usuarios (%d, %d) | Solicitante: %d | Compatibilidad: %.2f%% | Estado: %s",
                        rs.getInt("id_match"),
                        rs.getInt("id_usuario_1"),
                        rs.getInt("id_usuario_2"),
                        rs.getInt("id_solicitante"),
                        rs.getDouble("porcentaje_compatibilidad"),
                        rs.getString("estado")
                    ));
                }
            }
        }
        return resultados;
    }

    public boolean eliminarMatchEntreUsuarios(int usuarioA, int usuarioB) throws SQLException {
        int idMenor = Math.min(usuarioA, usuarioB);
        int idMayor = Math.max(usuarioA, usuarioB);
        String sql = "DELETE FROM MATCH_COMPATIBILIDAD WHERE id_usuario_1 = ? AND id_usuario_2 = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idMenor);
            ps.setInt(2, idMayor);
            return ps.executeUpdate() > 0;
        }
    }
}