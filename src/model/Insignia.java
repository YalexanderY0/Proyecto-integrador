package model;
public class Insignia {
    private int idInsignia;
    private String nombreInsignia;
    private String descripcion;
    private int puntosRequeridos;

    public int getIdInsignia() {
        return idInsignia;
    }

    public void setIdInsignia(int idInsignia) {
        this.idInsignia = idInsignia;
    }

    public String getNombreInsignia() {
        return nombreInsignia;
    }

    public void setNombreInsignia(String nombreInsignia) {
        this.nombreInsignia = nombreInsignia;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public int getPuntosRequeridos() {
        return puntosRequeridos;
    }

    public void setPuntosRequeridos(int puntosRequeridos) {
        this.puntosRequeridos = puntosRequeridos;
    }
}