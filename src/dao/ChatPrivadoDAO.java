package dao;

import config.DatabaseConfig;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import util.HttpUtil;

public class ChatPrivadoDAO {

    public void asegurarTablasChatPrivado() {
        String sqlChat = """
            CREATE TABLE IF NOT EXISTS CHAT_PRIVADO (
                id_chat INT AUTO_INCREMENT PRIMARY KEY,
                usuario_menor_id INT NOT NULL,
                usuario_mayor_id INT NOT NULL,
                origen_tipo VARCHAR(30) DEFAULT 'SOLICITUD',
                origen_id INT NULL,
                creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                UNIQUE KEY uq_par_usuarios (usuario_menor_id, usuario_mayor_id)
            )
            """;

        String sqlMensajes = """
            CREATE TABLE IF NOT EXISTS MENSAJE_PRIVADO (
                id_mensaje INT AUTO_INCREMENT PRIMARY KEY,
                id_chat INT NOT NULL,
                id_emisor INT NOT NULL,
                contenido TEXT NOT NULL,
                enviado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                INDEX idx_chat_enviado (id_chat, enviado_en),
                CONSTRAINT fk_msg_privado_chat FOREIGN KEY (id_chat)
                    REFERENCES CHAT_PRIVADO(id_chat) ON DELETE CASCADE
            )
            """;

        try (Connection conn = DatabaseConfig.getConnection();
             Statement st = conn.createStatement()) {
            st.execute(sqlChat);
            st.execute(sqlMensajes);
        } catch (Exception e) {
            System.err.println("Advertencia al asegurar tablas de chat privado: " + e.getMessage());
        }
    }

    /**
     * Crea o recupera un chat privado entre dos usuarios cuando se acepta una solicitud.
     * Ordena los IDs para evitar chats duplicados entre la misma pareja.
     */
    public int obtenerOCrearChatPrivado(int idUsuarioA, int idUsuarioB, String origenTipo, Integer origenId)
            throws SQLException {
        if (idUsuarioA <= 0 || idUsuarioB <= 0 || idUsuarioA == idUsuarioB) {
            throw new IllegalArgumentException("IDs de usuario inválidos para chat privado");
        }

        int menor = Math.min(idUsuarioA, idUsuarioB);
        int mayor = Math.max(idUsuarioA, idUsuarioB);

        String selectSql = "SELECT id_chat FROM CHAT_PRIVADO WHERE usuario_menor_id = ? AND usuario_mayor_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(selectSql)) {
            ps.setInt(1, menor);
            ps.setInt(2, mayor);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("id_chat");
                }
            }
        }

        String insertSql = """
            INSERT INTO CHAT_PRIVADO (usuario_menor_id, usuario_mayor_id, origen_tipo, origen_id)
            VALUES (?, ?, ?, ?)
            """;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, menor);
            ps.setInt(2, mayor);
            ps.setString(3, origenTipo != null ? origenTipo : "SOLICITUD");
            if (origenId != null && origenId > 0) {
                ps.setInt(4, origenId);
            } else {
                ps.setNull(4, java.sql.Types.INTEGER);
            }
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    int nuevoId = keys.getInt(1);
                    insertarMensajeSistema(conn, nuevoId,
                            "Solicitud aceptada. ¡Ya pueden conversar por chat privado!");
                    return nuevoId;
                }
            }
        }

        throw new SQLException("No se pudo crear el chat privado");
    }

    private void insertarMensajeSistema(Connection conn, int idChat, String texto) throws SQLException {
        String sql = "INSERT INTO MENSAJE_PRIVADO (id_chat, id_emisor, contenido) VALUES (?, 0, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idChat);
            ps.setString(2, texto);
            ps.executeUpdate();
        }
    }

    public String listarChatsDeUsuarioJson(int idUsuario) throws SQLException {
        String sql = """
            SELECT cp.id_chat,
                   cp.origen_tipo,
                   cp.origen_id,
                   cp.creado_en,
                   CASE WHEN cp.usuario_menor_id = ? THEN cp.usuario_mayor_id ELSE cp.usuario_menor_id END AS otro_usuario_id,
                   COALESCE(u.nombre, CONCAT('Usuario #', CASE WHEN cp.usuario_menor_id = ? THEN cp.usuario_mayor_id ELSE cp.usuario_menor_id END)) AS otro_nombre,
                   COALESCE(u.correo_inst, '') AS otro_correo,
                   (SELECT mp.contenido FROM MENSAJE_PRIVADO mp
                     WHERE mp.id_chat = cp.id_chat
                     ORDER BY mp.id_mensaje DESC LIMIT 1) AS ultimo_mensaje
            FROM CHAT_PRIVADO cp
            LEFT JOIN USUARIO u
                   ON u.id_usuario = CASE WHEN cp.usuario_menor_id = ? THEN cp.usuario_mayor_id ELSE cp.usuario_menor_id END
            WHERE cp.usuario_menor_id = ? OR cp.usuario_mayor_id = ?
            ORDER BY cp.id_chat DESC
            """;

        StringBuilder sb = new StringBuilder("[");
        boolean primero = true;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idUsuario);
            ps.setInt(2, idUsuario);
            ps.setInt(3, idUsuario);
            ps.setInt(4, idUsuario);
            ps.setInt(5, idUsuario);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (!primero) sb.append(",");
                    primero = false;
                    sb.append("{")
                      .append("\"idChat\":").append(rs.getInt("id_chat")).append(",")
                      .append("\"otroUsuarioId\":").append(rs.getInt("otro_usuario_id")).append(",")
                      .append("\"otroNombre\":\"").append(HttpUtil.escaparJson(rs.getString("otro_nombre"))).append("\",")
                      .append("\"otroCorreo\":\"").append(HttpUtil.escaparJson(rs.getString("otro_correo"))).append("\",")
                      .append("\"origenTipo\":\"").append(HttpUtil.escaparJson(rs.getString("origen_tipo"))).append("\",")
                      .append("\"origenId\":").append(rs.getInt("origen_id")).append(",")
                      .append("\"ultimoMensaje\":\"").append(HttpUtil.escaparJson(rs.getString("ultimo_mensaje"))).append("\"")
                      .append("}");
                }
            }
        }
        sb.append("]");
        return sb.toString();
    }

    public String listarMensajesJson(int idChat) throws SQLException {
        String sql = """
            SELECT mp.id_mensaje,
                   mp.id_chat,
                   mp.id_emisor,
                   COALESCE(u.nombre, CASE WHEN mp.id_emisor = 0 THEN 'Sistema' ELSE CONCAT('Usuario #', mp.id_emisor) END) AS nombre_emisor,
                   mp.contenido,
                   mp.enviado_en
            FROM MENSAJE_PRIVADO mp
            LEFT JOIN USUARIO u ON u.id_usuario = mp.id_emisor
            WHERE mp.id_chat = ?
            ORDER BY mp.id_mensaje ASC
            """;

        StringBuilder sb = new StringBuilder("[");
        boolean primero = true;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idChat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (!primero) sb.append(",");
                    primero = false;
                    Timestamp ts = rs.getTimestamp("enviado_en");
                    String fecha = ts != null ? ts.toInstant().toString() : Instant.now().toString();
                    sb.append("{")
                      .append("\"idMensaje\":").append(rs.getInt("id_mensaje")).append(",")
                      .append("\"idChat\":").append(rs.getInt("id_chat")).append(",")
                      .append("\"idEmisor\":").append(rs.getInt("id_emisor")).append(",")
                      .append("\"nombreEmisor\":\"").append(HttpUtil.escaparJson(rs.getString("nombre_emisor"))).append("\",")
                      .append("\"contenido\":\"").append(HttpUtil.escaparJson(rs.getString("contenido"))).append("\",")
                      .append("\"enviadoEn\":\"").append(HttpUtil.escaparJson(fecha)).append("\"")
                      .append("}");
                }
            }
        }
        sb.append("]");
        return sb.toString();
    }

    public int enviarMensaje(int idChat, int idEmisor, String contenido) throws SQLException {
        String sql = "INSERT INTO MENSAJE_PRIVADO (id_chat, id_emisor, contenido) VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, idChat);
            ps.setInt(2, idEmisor);
            ps.setString(3, contenido.trim());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }
        return 0;
    }
}