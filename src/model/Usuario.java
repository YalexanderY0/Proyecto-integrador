package model;
public class Usuario {
    private int idUsuario;
    private int idRol;
    private String nombre;
    private String correoInst;
    private String contrasenaHash;
    private int puntos;
    private int nivel;
    private boolean activo;

    public Usuario(int idUsuario, int idRol, String nombre, String correoInst,
                   int puntos, int nivel, boolean activo) {
        this(idUsuario, idRol, nombre, correoInst, null, puntos, nivel, activo);
    }

    public Usuario(int idUsuario, int idRol, String nombre, String correoInst,
                   String contrasenaHash, int puntos, int nivel, boolean activo) {
        this.idUsuario = idUsuario;
        this.idRol = idRol;
        this.nombre = nombre;
        this.correoInst = correoInst;
        this.contrasenaHash = contrasenaHash;
        this.puntos = puntos;
        this.nivel = nivel;
        this.activo = activo;
    }

    public static boolean esCorreoInstitucionalValido(String correo) {
        return correo != null && correo.trim().toLowerCase().endsWith("@uniajc.edu.co");
    }

    public int getIdUsuario() { return idUsuario; }
    public int getIdRol() { return idRol; }
    public String getNombre() { return nombre; }
    public String getCorreoInst() { return correoInst; }
    public String getContrasenaHash() { return contrasenaHash; }
    public int getPuntos() { return puntos; }
    public int getNivel() { return nivel; }
    public boolean isActivo() { return activo; }

    @Override
    public String toString() {
        return String.format("ID: %d | %s (%s) | Rol: %d | Puntos: %d | Nivel: %d | Activo: %s",
                idUsuario, nombre, correoInst, idRol, puntos, nivel, activo ? "Sí" : "No");
    }
}