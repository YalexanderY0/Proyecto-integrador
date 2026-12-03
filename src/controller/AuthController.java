package controller;

import config.DatabaseConfig;
import dto.UsuarioDTO;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Locale;
import model.Usuario;
import service.UsuarioService;
import util.HttpUtil;
import util.JsonUtil;

public class AuthController {

    private final UsuarioService usuarioService;

    public AuthController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    public com.sun.net.httpserver.HttpHandler loginHandler() {
        return exchange -> {
            if (HttpUtil.manejarPreflight(exchange)) {
                return;
            }
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                HttpUtil.enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido. Usa POST"));
                return;
            }

            try {
                String body = HttpUtil.leerCuerpo(exchange.getRequestBody());
                String correo = JsonUtil.extraerCampo(body, "correo");
                if (correo == null) {
                    correo = JsonUtil.extraerCampo(body, "correoInst");
                }
                String clave = JsonUtil.extraerCampo(body, "clave");
                if (clave == null) {
                    clave = JsonUtil.extraerCampo(body, "password");
                }

                UsuarioDTO dto = usuarioService.login(correo, clave);
                HttpUtil.enviarJson(exchange, 200, JsonUtil.usuarioDtoAJson(dto));
            } catch (IllegalArgumentException e) {
                System.err.println("Login validacion: " + e.getMessage());
                HttpUtil.enviarJson(exchange, 400, JsonUtil.errorJson(e.getMessage()));
            } catch (Exception e) {
                e.printStackTrace();
                HttpUtil.enviarJson(exchange, 500, JsonUtil.errorJson("Error interno: " + e.getMessage()));
            }
        };
    }

    public com.sun.net.httpserver.HttpHandler registroHandler() {
        return exchange -> {
            if (HttpUtil.manejarPreflight(exchange)) {
                return;
            }
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                HttpUtil.enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido. Usa POST"));
                return;
            }

            try {
                String body = HttpUtil.leerCuerpo(exchange.getRequestBody());
                String nombre = HttpUtil.extraerString(body, "nombre", "").trim();
                String correoInst = HttpUtil.extraerString(body, "correoInst", "").trim().toLowerCase(Locale.ROOT);
                if (correoInst.isEmpty()) {
                    correoInst = HttpUtil.extraerString(body, "correo", "").trim().toLowerCase(Locale.ROOT);
                }
                String clave = HttpUtil.extraerString(body, "clave", "");
                if (clave.isEmpty()) {
                    clave = HttpUtil.extraerString(body, "password", "");
                }

                if (nombre.isEmpty() || correoInst.isEmpty() || clave.isEmpty()) {
                    HttpUtil.enviarJson(exchange, 400,
                            JsonUtil.errorJson("Nombre, correo institucional y clave son obligatorios"));
                    return;
                }
                if (clave.length() < 6) {
                    HttpUtil.enviarJson(exchange, 400, JsonUtil.errorJson("La clave debe tener al menos 6 caracteres"));
                    return;
                }
                if (!Usuario.esCorreoInstitucionalValido(correoInst)) {
                    HttpUtil.enviarJson(exchange, 400,
                            JsonUtil.errorJson("El correo debe ser institucional (@uniajc.edu.co)"));
                    return;
                }

                try (Connection conn = DatabaseConfig.getConnection()) {
                    String checkSql = "SELECT id_usuario FROM USUARIO WHERE correo_inst = ?";
                    try (PreparedStatement psCheck = conn.prepareStatement(checkSql)) {
                        psCheck.setString(1, correoInst);
                        try (ResultSet rs = psCheck.executeQuery()) {
                            if (rs.next()) {
                                HttpUtil.enviarJson(exchange, 409,
                                        JsonUtil.errorJson("El correo institucional ya esta registrado"));
                                return;
                            }
                        }
                    }

                    String insertUsuarioSql = "INSERT INTO USUARIO (id_rol, nombre, correo_inst, contrasena_hash, puntos, nivel, activo) "
                            + "VALUES (1, ?, ?, ?, 0, 1, 1)";
                    int nuevoIdUsuario = 0;
                    try (PreparedStatement psIns = conn.prepareStatement(insertUsuarioSql,
                            Statement.RETURN_GENERATED_KEYS)) {
                        psIns.setString(1, nombre);
                        psIns.setString(2, correoInst);
                        psIns.setString(3, UsuarioService.generarHash(clave));
                        psIns.executeUpdate();

                        try (ResultSet keys = psIns.getGeneratedKeys()) {
                            if (keys.next()) {
                                nuevoIdUsuario = keys.getInt(1);
                            }
                        }
                    }

                    if (nuevoIdUsuario > 0) {
                        String insertPerfilSql = "INSERT INTO PERFIL_ACADEMICO (id_usuario, carrera, semestre, biografia) "
                                + "VALUES (?, 'Sin carrera registrada', 1, '') "
                                + "ON DUPLICATE KEY UPDATE id_usuario = id_usuario";
                        try (PreparedStatement psPerfil = conn.prepareStatement(insertPerfilSql)) {
                            psPerfil.setInt(1, nuevoIdUsuario);
                            psPerfil.executeUpdate();
                        }
                    }

                    HttpUtil.enviarJson(exchange, 201,
                            "{\"mensaje\":\"Cuenta de estudiante registrada correctamente\",\"idUsuario\":"
                                    + nuevoIdUsuario + ",\"idRol\":1}");
                }
            } catch (Exception e) {
                e.printStackTrace();
                HttpUtil.enviarJson(exchange, 500, JsonUtil.errorJson("Error interno al registrar: " + e.getMessage()));
            }
        };
    }
}