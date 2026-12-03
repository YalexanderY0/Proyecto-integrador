package service;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.SQLException;

import dao.UsuarioDAO;
import dto.UsuarioDTO;
import model.Usuario;

public class UsuarioService {

    public static final String CLAVE_ACCESO = "1114882390";

    private final UsuarioDAO usuarioDAO;

    public UsuarioService(UsuarioDAO usuarioDAO) {
        this.usuarioDAO = usuarioDAO;
    }

    public static String generarHash(String clave) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(clave.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("No se pudo generar el hash", e);
        }
    }

    public UsuarioDTO login(String correoInst, String claveIngresada) throws SQLException {
        if (correoInst == null || !Usuario.esCorreoInstitucionalValido(correoInst)) {
            throw new IllegalArgumentException("El correo debe ser institucional (@uniajc.edu.co)");
        }
        if (claveIngresada == null || claveIngresada.isEmpty()) {
            throw new IllegalArgumentException("Debes ingresar la contraseña");
        }

        Usuario usuario = usuarioDAO.buscarPorCorreo(correoInst.trim().toLowerCase());
        if (usuario == null || !usuario.isActivo()) {
            throw new IllegalArgumentException("Usuario no encontrado o inactivo");
        }

        String hashIngresado = generarHash(claveIngresada);
        String hashAlmacenado = usuario.getContrasenaHash();

        if (hashAlmacenado != null && !hashAlmacenado.isBlank()) {
            boolean coincideHash = hashAlmacenado.equalsIgnoreCase(hashIngresado);
            boolean coincideTextoPlano = hashAlmacenado.equals(claveIngresada);
            if (!coincideHash && !coincideTextoPlano) {
                throw new IllegalArgumentException("Contraseña incorrecta");
            }
        } else {
            String hashRespaldo = generarHash(CLAVE_ACCESO);
            if (!hashIngresado.equals(hashRespaldo)) {
                throw new IllegalArgumentException("Contraseña incorrecta");
            }
        }

        return UsuarioDTO.desdeUsuario(usuario);
    }
}