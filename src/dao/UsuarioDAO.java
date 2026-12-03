package dao; 

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

import config.DatabaseConfig;
import model.Usuario;

public class UsuarioDAO {

    public boolean registrarUsuario(String nombre, String correoInst, String contrasenaHash)
            throws SQLException {
        if (!Usuario.esCorreoInstitucionalValido(correoInst)) {
            throw new IllegalArgumentException("El correo debe pertenecer a @uniajc.edu.co");
        }

        String sql = """
            INSERT INTO USUARIO (id_rol, nombre, correo_inst, contrasena_hash)
            VALUES (1, ?, ?, ?)
            """;

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nombre.trim());
            ps.setString(2, correoInst.trim().toLowerCase());
            ps.setString(3, contrasenaHash);
            return ps.executeUpdate() > 0;
        }
    }

    public Usuario buscarPorCorreo(String correoInst) throws SQLException {
        String sql = """
            SELECT id_usuario, id_rol, nombre, correo_inst, contrasena_hash, puntos, nivel, activo
            FROM USUARIO
            WHERE correo_inst = ?
            """;

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, correoInst.trim().toLowerCase());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new Usuario(
                        rs.getInt("id_usuario"),
                        rs.getInt("id_rol"),
                        rs.getString("nombre"),
                        rs.getString("correo_inst"),
                        rs.getString("contrasena_hash"),
                        rs.getInt("puntos"),
                        rs.getInt("nivel"),
                        rs.getInt("activo") == 1
                    );
                }
            }
        }
        return null;
    }

    public List<Usuario> listarUsuariosActivos() throws SQLException {
        String sql = """
            SELECT id_usuario, id_rol, nombre, correo_inst, puntos, nivel, activo
            FROM USUARIO
            WHERE activo = 1
            ORDER BY id_usuario ASC
            """;

        List<Usuario> lista = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                lista.add(new Usuario(
                    rs.getInt("id_usuario"),
                    rs.getInt("id_rol"),
                    rs.getString("nombre"),
                    rs.getString("correo_inst"),
                    rs.getInt("puntos"),
                    rs.getInt("nivel"),
                    rs.getInt("activo") == 1
                ));
            }
        }
        return lista;
    }

    public boolean sumarPuntosYActualizarNivel(int idUsuario, int puntosGanados) throws SQLException {
        if (puntosGanados <= 0) {
            throw new IllegalArgumentException("Los puntos deben ser mayores a 0");
        }

        String sql = """
            UPDATE USUARIO
            SET puntos = puntos + ?,
                nivel = GREATEST(1, FLOOR((puntos + ?) / 100) + 1)
            WHERE id_usuario = ? AND activo = 1
            """;

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, puntosGanados);
            ps.setInt(2, puntosGanados);
            ps.setInt(3, idUsuario);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean actualizarNombre(int idUsuario, String nuevoNombre) throws SQLException {
        if (nuevoNombre == null || nuevoNombre.trim().isEmpty()) {
            throw new IllegalArgumentException("El nombre no puede estar vacío");
        }
        String sql = "UPDATE USUARIO SET nombre = ? WHERE id_usuario = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nuevoNombre.trim());
            ps.setInt(2, idUsuario);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean desactivarUsuario(int idUsuario) throws SQLException {
        String sql = "UPDATE USUARIO SET activo = 0 WHERE id_usuario = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idUsuario);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean reactivarUsuario(int idUsuario) throws SQLException {
        String sql = "UPDATE USUARIO SET activo = 1 WHERE id_usuario = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idUsuario);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean eliminarPorCorreo(String correoInst) throws SQLException {
        String sql = "DELETE FROM USUARIO WHERE correo_inst = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, correoInst.trim().toLowerCase());
            return ps.executeUpdate() > 0;
        }
    }
}