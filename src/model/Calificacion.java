package model;
import java.time.LocalDateTime;

public class Calificacion {
  private int idCalificacion;
  private int idEvaluador;
  private int idEvaluado;
  private int puntaje;
  private String comentario;
  private LocalDateTime fechaCalificacion;

  public int getIdCalificacion() { return idCalificacion; }
  public void setIdCalificacion(int idCalificacion) { this.idCalificacion = idCalificacion; }

  public int getIdEvaluador() { return idEvaluador; }
  public void setIdEvaluador(int idEvaluador) { this.idEvaluador = idEvaluador; }

  public int getIdEvaluado() { return idEvaluado; }
  public void setIdEvaluado(int idEvaluado) { this.idEvaluado = idEvaluado; }

  public int getPuntaje() { return puntaje; }
  public void setPuntaje(int puntaje) { this.puntaje = puntaje; }

  public String getComentario() { return comentario; }
  public void setComentario(String comentario) { this.comentario = comentario; }

  public LocalDateTime getFechaCalificacion() { return fechaCalificacion; }
  public void setFechaCalificacion(LocalDateTime fechaCalificacion) { this.fechaCalificacion = fechaCalificacion; }
}