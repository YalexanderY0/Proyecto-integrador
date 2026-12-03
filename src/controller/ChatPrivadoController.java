package controller;

import com.sun.net.httpserver.HttpHandler;
import dao.ChatPrivadoDAO;
import util.HttpUtil;
import util.JsonUtil;

public class ChatPrivadoController {

    private final ChatPrivadoDAO chatPrivadoDAO;

    public ChatPrivadoController(ChatPrivadoDAO chatPrivadoDAO) {
        this.chatPrivadoDAO = chatPrivadoDAO;
    }

    public HttpHandler chatsHandler() {
        return exchange -> {
            if (HttpUtil.manejarPreflight(exchange)) {
                return;
            }
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                HttpUtil.enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido. Usa GET"));
                return;
            }

            try {
                int idChat = HttpUtil.obtenerParametroInt(exchange, "idChat");
                if (idChat > 0) {
                    HttpUtil.enviarJson(exchange, 200, chatPrivadoDAO.listarMensajesJson(idChat));
                    return;
                }

                int idUsuario = HttpUtil.obtenerParametroInt(exchange, "idUsuario");
                if (idUsuario <= 0) {
                    HttpUtil.enviarJson(exchange, 400, JsonUtil.errorJson("Falta idUsuario o idChat"));
                    return;
                }

                HttpUtil.enviarJson(exchange, 200, chatPrivadoDAO.listarChatsDeUsuarioJson(idUsuario));
            } catch (Exception e) {
                e.printStackTrace();
                HttpUtil.enviarJson(exchange, 500,
                        JsonUtil.errorJson("Error al consultar chat privado: " + e.getMessage()));
            }
        };
    }

    public HttpHandler mensajesPrivadosHandler() {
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
                int idChat = HttpUtil.extraerInt(body, "idChat", 0);
                int idEmisor = HttpUtil.extraerInt(body, "idEmisor", 0);
                String contenido = HttpUtil.extraerString(body, "contenido", "");
                if (contenido.isBlank()) {
                    contenido = HttpUtil.extraerString(body, "mensaje", "");
                }

                if (idChat <= 0 || idEmisor <= 0 || contenido.trim().isEmpty()) {
                    HttpUtil.enviarJson(exchange, 400,
                            JsonUtil.errorJson("idChat, idEmisor y contenido son obligatorios"));
                    return;
                }

                int idMensaje = chatPrivadoDAO.enviarMensaje(idChat, idEmisor, contenido);
                HttpUtil.enviarJson(exchange, 201,
                        "{\"mensaje\":\"Mensaje privado enviado\",\"idMensaje\":" + idMensaje + ",\"idChat\":" + idChat + "}");
            } catch (Exception e) {
                e.printStackTrace();
                HttpUtil.enviarJson(exchange, 500,
                        JsonUtil.errorJson("Error al enviar mensaje privado: " + e.getMessage()));
            }
        };
    }
}
