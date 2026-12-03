package controller;

import com.sun.net.httpserver.HttpHandler;
import dao.GrupoDAO;
import util.HttpUtil;
import util.JsonUtil;

public class GrupoController {

    private final GrupoDAO grupoDAO;

    public GrupoController(GrupoDAO grupoDAO) {
        this.grupoDAO = grupoDAO;
    }

    public HttpHandler gruposHandler() {
        return exchange -> {
            if (HttpUtil.manejarPreflight(exchange)) {
                return;
            }
            String method = exchange.getRequestMethod();

            if ("GET".equalsIgnoreCase(method)) {
                int idUsuario = HttpUtil.obtenerParametroInt(exchange, "idUsuario");
                try {
                    HttpUtil.enviarJson(exchange, 200, grupoDAO.listarGruposJson(idUsuario));
                } catch (Exception e) {
                    HttpUtil.enviarJson(exchange, 500, JsonUtil.errorJson("Error al listar grupos: " + e.getMessage()));
                }
                return;
            }

            if ("POST".equalsIgnoreCase(method)) {
                try {
                    String body = HttpUtil.leerCuerpo(exchange.getRequestBody());
                    int idLider = HttpUtil.extraerInt(body, "idLider", 0);
                    int idAsignatura = HttpUtil.extraerInt(body, "idAsignatura", 1);
                    String nombreGrupo = HttpUtil.extraerString(body, "nombreGrupo", "").trim();
                    int cupoMaximo = HttpUtil.extraerInt(body, "cupoMaximo", 5);

                    if (idLider <= 0 || nombreGrupo.isEmpty()) {
                        HttpUtil.enviarJson(exchange, 400, JsonUtil.errorJson("idLider y nombreGrupo son obligatorios"));
                        return;
                    }

                    grupoDAO.crearGrupo(idLider, idAsignatura, nombreGrupo, cupoMaximo);
                    HttpUtil.enviarJson(exchange, 200, "{\"mensaje\":\"Grupo creado correctamente\"}");
                } catch (Exception e) {
                    HttpUtil.enviarJson(exchange, 500, JsonUtil.errorJson("Error al crear grupo: " + e.getMessage()));
                }
                return;
            }

            if ("PUT".equalsIgnoreCase(method)) {
                try {
                    String body = HttpUtil.leerCuerpo(exchange.getRequestBody());
                    int idGrupo = HttpUtil.extraerInt(body, "idGrupo", 0);
                    int idUsuario = HttpUtil.extraerInt(body, "idUsuario", 0);

                    if (idGrupo <= 0 || idUsuario <= 0) {
                        HttpUtil.enviarJson(exchange, 400, JsonUtil.errorJson("Faltan idGrupo o idUsuario"));
                        return;
                    }

                    grupoDAO.unirUsuarioAGrupo(idGrupo, idUsuario);
                    HttpUtil.enviarJson(exchange, 200, "{\"mensaje\":\"Te uniste al grupo\"}");
                } catch (Exception e) {
                    HttpUtil.enviarJson(exchange, 500, JsonUtil.errorJson("Error al unirse al grupo: " + e.getMessage()));
                }
                return;
            }

            HttpUtil.enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido"));
        };
    }

    public HttpHandler mensajesHandler() {
        return exchange -> {
            if (HttpUtil.manejarPreflight(exchange)) {
                return;
            }
            String method = exchange.getRequestMethod();

            if ("GET".equalsIgnoreCase(method)) {
                int idGrupo = HttpUtil.obtenerParametroInt(exchange, "idGrupo");
                int idUsuario = HttpUtil.obtenerParametroInt(exchange, "idUsuario");
                int idAmigo = HttpUtil.obtenerParametroInt(exchange, "idAmigo");

                if (idGrupo > 0) {
                    try {
                        HttpUtil.enviarJson(exchange, 200, grupoDAO.listarMensajesGrupoJson(idGrupo));
                    } catch (Exception e) {
                        HttpUtil.enviarJson(exchange, 500,
                                JsonUtil.errorJson("Error al cargar mensajes: " + e.getMessage()));
                    }
                    return;
                }

                if (idUsuario > 0 && idAmigo > 0) {
                    try {
                        HttpUtil.enviarJson(exchange, 200, grupoDAO.listarMensajesPrivadosJson(idUsuario, idAmigo));
                    } catch (Exception e) {
                        HttpUtil.enviarJson(exchange, 500,
                                JsonUtil.errorJson("Error al cargar chat directo: " + e.getMessage()));
                    }
                    return;
                }

                HttpUtil.enviarJson(exchange, 400, JsonUtil.errorJson("Falta idGrupo o (idUsuario e idAmigo)"));
                return;
            }

            if ("POST".equalsIgnoreCase(method)) {
                try {
                    String body = HttpUtil.leerCuerpo(exchange.getRequestBody());
                    int idEmisor = HttpUtil.extraerInt(body, "idEmisor", 0);
                    int idGrupo = HttpUtil.extraerInt(body, "idGrupo", 0);
                    int idReceptor = HttpUtil.extraerInt(body, "idReceptor", 0);
                    String contenido = HttpUtil.extraerString(body, "contenido", "").trim();

                    if (idEmisor <= 0 || contenido.isEmpty() || (idGrupo <= 0 && idReceptor <= 0)) {
                        HttpUtil.enviarJson(exchange, 400,
                                JsonUtil.errorJson("idEmisor, contenido y (idGrupo o idReceptor) son obligatorios"));
                        return;
                    }

                    grupoDAO.enviarMensaje(idEmisor, idReceptor, idGrupo, contenido);
                    HttpUtil.enviarJson(exchange, 200, "{\"mensaje\":\"Mensaje enviado\"}");
                } catch (Exception e) {
                    HttpUtil.enviarJson(exchange, 500, JsonUtil.errorJson("Error al enviar mensaje: " + e.getMessage()));
                }
                return;
            }

            HttpUtil.enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido"));
        };
    }
}
