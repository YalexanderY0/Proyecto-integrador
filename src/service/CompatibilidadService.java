package service;

import java.sql.SQLException;

import dao.MatchDAO;
import model.Usuario;

public class CompatibilidadService {

    private final MatchDAO matchDAO;

    public CompatibilidadService(MatchDAO matchDAO) {
        this.matchDAO = matchDAO;
    }

    public double calcularCompatibilidad(Usuario usuarioA, Usuario usuarioB, int matchesPrevios) {
        if (usuarioA == null || usuarioB == null) {
            throw new IllegalArgumentException("Ambos usuarios deben existir para calcular compatibilidad");
        }
        if (usuarioA.getIdUsuario() == usuarioB.getIdUsuario()) {
            throw new IllegalArgumentException("No se puede calcular compatibilidad del mismo usuario consigo mismo");
        }

        // Base de afinidad institucional y participación activa
        double puntaje = 50.0;
        if (usuarioA.isActivo() && usuarioB.isActivo()) {
            puntaje += 15.0;
        }

        // Cercanía de nivel (máximo +20 puntos: pierde 5 pts por cada nivel de diferencia)
        int diferenciaNivel = Math.abs(usuarioA.getNivel() - usuarioB.getNivel());
        puntaje += Math.max(0.0, 20.0 - (diferenciaNivel * 5.0));

        // Bonificación por actividad/matches previos (hasta +15 puntos)
        puntaje += Math.min(15.0, Math.max(0, matchesPrevios) * 5.0);

        return Math.min(100.0, Math.max(0.0, puntaje));
    }

    public double calcularYRegistrarMatch(Usuario solicitante, Usuario objetivo) throws SQLException {
        int previos = matchDAO.listarMatchesDeUsuario(solicitante.getIdUsuario()).size();
        double porcentaje = calcularCompatibilidad(solicitante, objetivo, previos);
        matchDAO.registrarOActualizarMatch(solicitante.getIdUsuario(), objetivo.getIdUsuario(), porcentaje);
        return porcentaje;
    }
}