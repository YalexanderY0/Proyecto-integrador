package controller;

import com.sun.net.httpserver.HttpHandler;
import dao.ChatPrivadoDAO;
import dao.TutoriaDAO;
import java.sql.SQLException;
import java.util.Locale;
import util.HttpUtil;
import util.JsonUtil;

public class TutoriaController {

    private final TutoriaDAO tutoriaDAO;
    private final ChatPrivadoDAO chatPrivadoDAO;

    public TutoriaController(TutoriaDAO tutoriaDAO) {
        this(tutoriaDAO, new ChatPrivadoDAO());
    }

    public TutoriaController(TutoriaDAO tutoriaDAO, ChatPrivadoDAO chatPrivadoDAO) {
        this.tutoriaDAO = tutoriaDAO;
        this.chatPrivadoDAO = chatPrivadoDAO;
    }

    public HttpHandler tutoriasHandler() {
        return exchange -> {
            if (HttpUtil.manejarPreflight(exchange)) {
                return;
            }
            String method = exchange.getRequestMethod();

            if ("GET".equalsIgnoreCase(method)) {
                int idUsuario = HttpUtil.obtenerParametroInt(exchange, "idUsuario");
                try {
                    HttpUtil.enviarJson(exchange, 200, tutoriaDAO.listarTutoriasJson(idUsuario));
                } catch (Exception e) {
                    HttpUtil.enviarJson(exchange, 500, JsonUtil.errorJson("Error al listar tutorias: " + e.getMessage()));
                }
                return;
            }

            if ("POST".equalsIgnoreCase(method)) {
                try {
                    String body = HttpUtil.leerCuerpo(exchange.getRequestBody());
                    int idTutor = HttpUtil.extraerInt(body, "idTutor", 0);
                    int idAsignatura = HttpUtil.extraerInt(body, "idAsignatura", 3);
                    String tema = HttpUtil.extraerString(body, "tema", "").trim();
                    String fechaSesion = HttpUtil.extraerString(body, "fechaSesion", "").trim();
                    String horaInicio = HttpUtil.extraerString(body, "horaInicio", "").trim();
                    String lugar = HttpUtil.extraerString(body, "lugar", "").trim();

                    if (idTutor <= 0 || tema.isEmpty() || fechaSesion.isEmpty() || horaInicio.isEmpty()) {
                        HttpUtil.enviarJson(exchange, 400,
                                JsonUtil.errorJson("idTutor, tema, fechaSesion y horaInicio son obligatorios"));
                        return;
                    }

                    tutoriaDAO.crearTutoria(idTutor, idAsignatura, tema, fechaSesion, horaInicio, lugar);
                    HttpUtil.enviarJson(exchange, 200, "{\"mensaje\":\"Tutoria registrada correctamente\"}");
                } catch (SQLException e) {
                    HttpUtil.enviarJson(exchange, 400,
                            JsonUtil.errorJson("No se pudo crear la tutoria: " + e.getMessage()));
                } catch (Exception e) {
                    HttpUtil.enviarJson(exchange, 500, JsonUtil.errorJson("Error al crear tutoria: " + e.getMessage()));
                }
                return;
            }

            HttpUtil.enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido"));
        };
    }

    public HttpHandler solicitudesHandler() {
        return exchange -> {
            if (HttpUtil.manejarPreflight(exchange)) {
                return;
            }
            String method = exchange.getRequestMethod();

            if ("GET".equalsIgnoreCase(method)) {
                int idTutor = HttpUtil.obtenerParametroInt(exchange, "idTutor");
                int idEstudiante = HttpUtil.obtenerParametroInt(exchange, "idEstudiante");

                if (idTutor > 0) {
                    try {
                        HttpUtil.enviarJson(exchange, 200, tutoriaDAO.listarSolicitudesTutorJson(idTutor));
                    } catch (Exception e) {
                        HttpUtil.enviarJson(exchange, 500,
                                JsonUtil.errorJson("Error al listar solicitudes: " + e.getMessage()));
                    }
                    return;
                }

                if (idEstudiante > 0) {
                    try {
                        HttpUtil.enviarJson(exchange, 200, tutoriaDAO.listarSolicitudesEstudianteJson(idEstudiante));
                    } catch (Exception e) {
                        HttpUtil.enviarJson(exchange, 500,
                                JsonUtil.errorJson("Error al consultar tus solicitudes: " + e.getMessage()));
                    }
                    return;
                }

                HttpUtil.enviarJson(exchange, 400, JsonUtil.errorJson("Falta idTutor o idEstudiante"));
                return;
            }

            if ("POST".equalsIgnoreCase(method)) {
                try {
                    String body = HttpUtil.leerCuerpo(exchange.getRequestBody());
                    int idTutoria = HttpUtil.extraerInt(body, "idTutoria", 0);
                    int idEstudiante = HttpUtil.extraerInt(body, "idEstudiante", 0);
                    String mensaje = HttpUtil.extraerString(body, "mensaje", "").trim();

                    if (idTutoria <= 0 || idEstudiante <= 0) {
                        HttpUtil.enviarJson(exchange, 400, JsonUtil.errorJson("Faltan idTutoria o idEstudiante"));
                        return;
                    }

                    String resultado = tutoriaDAO.crearSolicitud(idTutoria, idEstudiante, mensaje);
                    switch (resultado) {
                        case "NOT_FOUND" ->
                            HttpUtil.enviarJson(exchange, 404, JsonUtil.errorJson("La tutoria no existe"));
                        case "SELF" ->
                            HttpUtil.enviarJson(exchange, 400,
                                    JsonUtil.errorJson("No puedes enviarte una solicitud a tu propia tutoria"));
                        default ->
                            HttpUtil.enviarJson(exchange, 200, "{\"mensaje\":\"Solicitud enviada al tutor\"}");
                    }
                } catch (Exception e) {
                    HttpUtil.enviarJson(exchange, 500,
                            JsonUtil.errorJson("Error al enviar solicitud de tutoria: " + e.getMessage()));
                }
                return;
            }

            if ("PUT".equalsIgnoreCase(method)) {
                try {
                    String body = HttpUtil.leerCuerpo(exchange.getRequestBody());
                    int idSolicitud = HttpUtil.extraerInt(body, "idSolicitud", 0);
                    String estado = HttpUtil.extraerString(body, "estado", "").trim().toUpperCase(Locale.ROOT);

                    if (idSolicitud <= 0 || (!"ACEPTADA".equals(estado) && !"RECHAZADA".equals(estado)
                            && !"PENDIENTE".equals(estado))) {
                        HttpUtil.enviarJson(exchange, 400,
                                JsonUtil.errorJson("Datos invalidos para actualizar solicitud"));
                        return;
                    }

                    boolean actualizada = tutoriaDAO.actualizarEstadoSolicitud(idSolicitud, estado);
                    if (actualizada) {
                        int idChatPrivado = 0;
                        if ("ACEPTADA".equals(estado)) {
                            int[] participantes = tutoriaDAO.obtenerParticipantesSolicitud(idSolicitud);
                            if (participantes != null && participantes.length == 2) {
                                idChatPrivado = chatPrivadoDAO.obtenerOCrearChatPrivado(
                                        participantes[0],
                                        participantes[1],
                                        "SOLICITUD_TUTORIA",
                                        idSolicitud
                                );
                            }
                        }
                        HttpUtil.enviarJson(exchange, 200,
                                "{\"mensaje\":\"Solicitud " + estado.toLowerCase(Locale.ROOT)
                                        + "\",\"idChatPrivado\":" + idChatPrivado + "}");
                    } else {
                        HttpUtil.enviarJson(exchange, 404, JsonUtil.errorJson("Solicitud no encontrada"));
                    }
                } catch (Exception e) {
                    HttpUtil.enviarJson(exchange, 500,
                            JsonUtil.errorJson("Error al actualizar solicitud: " + e.getMessage()));
                }
                return;
            }

            HttpUtil.enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido"));
        };
    }

    public HttpHandler adminTutoriasHandler() {
        return exchange -> {
            if (HttpUtil.manejarPreflight(exchange)) {
                return;
            }
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                HttpUtil.enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido"));
                return;
            }
            try {
                HttpUtil.enviarJson(exchange, 200, tutoriaDAO.listarAdminTutoriasJson());
            } catch (Exception e) {
                HttpUtil.enviarJson(exchange, 500,
                        JsonUtil.errorJson("Error al consultar tutorias del admin: " + e.getMessage()));
            }
        };
    }
}