package dto;

import model.Usuario;

public class UsuarioDTO {
    private final int idUsuario;
    private final int idRol;
    private final String nombre;
    private final String correoInst;
    private final int puntos;
    private final int nivel;
    private final boolean activo;

    public UsuarioDTO(int idUsuario, int idRol, String nombre, String correoInst,
                      int puntos, int nivel, boolean activo) {
        this.idUsuario = idUsuario;
        this.idRol = idRol;
        this.nombre = nombre != null ? nombre : "";
        this.correoInst = correoInst != null ? correoInst : "";
        this.puntos = puntos;
        this.nivel = Math.max(1, nivel);
        this.activo = activo;
    }

    public static UsuarioDTO desdeUsuario(Usuario u) {
        if (u == null) {
            return null;
        }
        return new UsuarioDTO(
            u.getIdUsuario(),
            u.getIdRol(),
            u.getNombre(),
            u.getCorreoInst(),
            u.getPuntos(),
            u.getNivel(),
            u.isActivo()
        );
    }

    public int getIdUsuario() { return idUsuario; }
    public int getIdRol() { return idRol; }
    public String getNombre() { return nombre; }
    public String getCorreoInst() { return correoInst; }
    public int getPuntos() { return puntos; }
    public int getNivel() { return nivel; }
    public boolean isActivo() { return activo; }
}