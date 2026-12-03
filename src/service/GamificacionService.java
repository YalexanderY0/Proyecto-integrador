package service;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import config.DatabaseConfig;
import model.Insignia;

public class GamificacionService {

    public int registrarCalificacion(int idEvaluador, int idEvaluado, int puntaje, String comentario)
            throws SQLException {
        if (idEvaluador == idEvaluado) {
            throw new IllegalArgumentException("Un usuario no puede calificarse a sí mismo.");
        }
        if (puntaje < 1 || puntaje > 5) {
            throw new IllegalArgumentException("El puntaje debe estar entre 1 y 5.");
        }

        String buscarCalSql = "SELECT puntaje FROM CALIFICACION WHERE id_evaluador = ? AND id_evaluado = ? LIMIT 1";
        String insertCalSql = "INSERT INTO CALIFICACION (id_evaluador, id_evaluado, puntaje, comentario) VALUES (?, ?, ?, ?)";
        String updateCalSql = "UPDATE CALIFICACION SET puntaje = ?, comentario = ? WHERE id_evaluador = ? AND id_evaluado = ?";
        String updateUsuarioSql = "UPDATE USUARIO "
                + "SET puntos = GREATEST(0, puntos + ?), "
                + "nivel = GREATEST(1, 1 + FLOOR(GREATEST(0, puntos + ?) / 100)) "
                + "WHERE id_usuario = ?";

        Connection conn = DatabaseConfig.getConnection();
        try {
            conn.setAutoCommit(false);

            Integer puntajeAnterior = null;
            try (PreparedStatement psBuscar = conn.prepareStatement(buscarCalSql)) {
                psBuscar.setInt(1, idEvaluador);
                psBuscar.setInt(2, idEvaluado);
                try (ResultSet rs = psBuscar.executeQuery()) {
                    if (rs.next()) {
                        puntajeAnterior = rs.getInt("puntaje");
                    }
                }
            }

            int deltaPuntos;
            if (puntajeAnterior == null) {
                try (PreparedStatement psCal = conn.prepareStatement(insertCalSql)) {
                    psCal.setInt(1, idEvaluador);
                    psCal.setInt(2, idEvaluado);
                    psCal.setInt(3, puntaje);
                    psCal.setString(4, comentario);
                    psCal.executeUpdate();
                }
                deltaPuntos = puntaje * 10;
            } else {
                try (PreparedStatement psUpdateCal = conn.prepareStatement(updateCalSql)) {
                    psUpdateCal.setInt(1, puntaje);
                    psUpdateCal.setString(2, comentario);
                    psUpdateCal.setInt(3, idEvaluador);
                    psUpdateCal.setInt(4, idEvaluado);
                    psUpdateCal.executeUpdate();
                }
                deltaPuntos = (puntaje - puntajeAnterior) * 10;
            }

            try (PreparedStatement psUsr = conn.prepareStatement(updateUsuarioSql)) {
                psUsr.setInt(1, deltaPuntos);
                psUsr.setInt(2, deltaPuntos);
                psUsr.setInt(3, idEvaluado);
                psUsr.executeUpdate();
            }

            int puntosActuales = obtenerPuntosUsuario(conn, idEvaluado);
            evaluarYAsignarInsignias(conn, idEvaluado, puntosActuales);

            conn.commit();
            return puntosActuales;
        } catch (Exception ex) {
            try {
                conn.rollback();
            } catch (SQLException ignored) {
            }
            if (ex instanceof SQLException) {
                throw (SQLException) ex;
            }
            if (ex instanceof RuntimeException) {
                throw (RuntimeException) ex;
            }
            throw new SQLException(ex.getMessage());
        } finally {
            try {
                conn.setAutoCommit(true);
                conn.close();
            } catch (SQLException ignored) {
            }
        }
    }

    private int obtenerPuntosUsuario(Connection conn, int idUsuario) throws SQLException {
        String sql = "SELECT puntos FROM USUARIO WHERE id_usuario = ?";
        PreparedStatement ps = conn.prepareStatement(sql);
        ps.setInt(1, idUsuario);
        ResultSet rs = ps.executeQuery();
        int puntos = 0;
        if (rs.next()) {
            puntos = rs.getInt("puntos");
        }
        rs.close();
        ps.close();
        return puntos;
    }

    public void evaluarYAsignarInsignias(Connection conn, int idUsuario, int puntosActuales)
            throws SQLException {
        String elegiblesSql = "SELECT i.id_insignia FROM INSIGNIA i "
                + "WHERE i.puntos_requeridos <= ? "
                + "AND NOT EXISTS ("
                + "  SELECT 1 FROM USUARIO_INSIGNIA ui "
                + "  WHERE ui.id_usuario = ? AND ui.id_insignia = i.id_insignia"
                + ")";
        String insertUiSql = "INSERT INTO USUARIO_INSIGNIA (id_usuario, id_insignia) VALUES (?, ?)";

        List<Integer> nuevas = new ArrayList<Integer>();
        PreparedStatement ps = conn.prepareStatement(elegiblesSql);
        ps.setInt(1, puntosActuales);
        ps.setInt(2, idUsuario);
        ResultSet rs = ps.executeQuery();
        while (rs.next()) {
            nuevas.add(Integer.valueOf(rs.getInt("id_insignia")));
        }
        rs.close();
        ps.close();

        if (!nuevas.isEmpty()) {
            PreparedStatement psInsert = conn.prepareStatement(insertUiSql);
            for (int i = 0; i < nuevas.size(); i++) {
                psInsert.setInt(1, idUsuario);
                psInsert.setInt(2, nuevas.get(i).intValue());
                psInsert.addBatch();
            }
            psInsert.executeBatch();
            psInsert.close();
        }
    }

    public List<Insignia> obtenerInsigniasDeUsuario(int idUsuario) throws SQLException {
        String sql = "SELECT i.id_insignia, i.nombre_insignia, i.descripcion, i.puntos_requeridos "
                + "FROM INSIGNIA i "
                + "INNER JOIN USUARIO_INSIGNIA ui ON ui.id_insignia = i.id_insignia "
                + "WHERE ui.id_usuario = ? "
                + "ORDER BY i.puntos_requeridos ASC";

        List<Insignia> insignias = new ArrayList<Insignia>();
        Connection conn = DatabaseConfig.getConnection();
        try {
            PreparedStatement ps = conn.prepareStatement(sql);
            ps.setInt(1, idUsuario);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Insignia ins = new Insignia();
                ins.setIdInsignia(rs.getInt("id_insignia"));
                ins.setNombreInsignia(rs.getString("nombre_insignia"));
                ins.setDescripcion(rs.getString("descripcion"));
                ins.setPuntosRequeridos(rs.getInt("puntos_requeridos"));
                insignias.add(ins);
            }
            rs.close();
            ps.close();
        } finally {
            try {
                conn.close();
            } catch (SQLException ignored) {
            }
        }
        return insignias;
    }

    public String obtenerResumenJson(int idUsuario) throws SQLException {
        String sql = "SELECT id_usuario, nombre, puntos, nivel, insignias, promedio_calificacion "
                + "FROM v_ranking WHERE id_usuario = ?";

        Connection conn = DatabaseConfig.getConnection();
        try {
            PreparedStatement ps = conn.prepareStatement(sql);
            ps.setInt(1, idUsuario);
            ResultSet rs = ps.executeQuery();
            String json = "{}";
            if (rs.next()) {
                int id = rs.getInt("id_usuario");
                String nombre = escapar(rs.getString("nombre"));
                int puntos = rs.getInt("puntos");
                int nivel = rs.getInt("nivel");
                int totalIns = rs.getInt("insignias");
                double promedio = rs.getDouble("promedio_calificacion");
                json = "{\"idUsuario\":" + id
                        + ",\"nombre\":\"" + nombre + "\""
                        + ",\"puntos\":" + puntos
                        + ",\"nivel\":" + nivel
                        + ",\"totalInsignias\":" + totalIns
                        + ",\"promedioCalificacion\":" + promedio + "}";
            }
            rs.close();
            ps.close();
            return json;
        } finally {
            try {
                conn.close();
            } catch (SQLException ignored) {
            }
        }
    }

    public String obtenerRankingJson() throws SQLException {
        String sql = "SELECT id_usuario, nombre, puntos, nivel, insignias, promedio_calificacion "
                + "FROM v_ranking ORDER BY puntos DESC, promedio_calificacion DESC";

        List<String> filas = new ArrayList<String>();
        Connection conn = DatabaseConfig.getConnection();
        try {
            PreparedStatement ps = conn.prepareStatement(sql);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                int id = rs.getInt("id_usuario");
                String nombre = escapar(rs.getString("nombre"));
                int puntos = rs.getInt("puntos");
                int nivel = rs.getInt("nivel");
                int totalIns = rs.getInt("insignias");
                double promedio = rs.getDouble("promedio_calificacion");
                String item = "{\"idUsuario\":" + id
                        + ",\"nombre\":\"" + nombre + "\""
                        + ",\"puntos\":" + puntos
                        + ",\"nivel\":" + nivel
                        + ",\"insignias\":" + totalIns
                        + ",\"promedioCalificacion\":" + promedio + "}";
                filas.add(item);
            }
            rs.close();
            ps.close();
        } finally {
            try {
                conn.close();
            } catch (SQLException ignored) {
            }
        }
        return "[" + String.join(",", filas) + "]";
    }

    private String escapar(String texto) {
        if (texto == null) {
            return "";
        }
        return texto.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}