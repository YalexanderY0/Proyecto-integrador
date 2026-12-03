package controller;

import com.sun.net.httpserver.HttpHandler;
import service.GamificacionService;
import util.HttpUtil;
import util.JsonUtil;

public class GamificacionController {

    private final GamificacionService gamificacionService;

    public GamificacionController(GamificacionService gamificacionService) {
        this.gamificacionService = gamificacionService;
    }

    public HttpHandler resumenHandler() {
        return exchange -> {
            if (HttpUtil.manejarPreflight(exchange)) {
                return;
            }
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                HttpUtil.enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido"));
                return;
            }
            try {
                int idUsuario = HttpUtil.obtenerParametroInt(exchange, "idUsuario");
                if (idUsuario <= 0) {
                    HttpUtil.enviarJson(exchange, 400, JsonUtil.errorJson("Falta idUsuario valido"));
                    return;
                }
                HttpUtil.enviarJson(exchange, 200, gamificacionService.obtenerResumenJson(idUsuario));
            } catch (Exception e) {
                HttpUtil.enviarJson(exchange, 500, JsonUtil.errorJson("Error al consultar resumen: " + e.getMessage()));
            }
        };
    }

    public HttpHandler calificarHandler() {
        return exchange -> {
            if (HttpUtil.manejarPreflight(exchange)) {
                return;
            }
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                HttpUtil.enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido"));
                return;
            }
            try {
                String body = HttpUtil.leerCuerpo(exchange.getRequestBody());
                int idEvaluador = HttpUtil.extraerInt(body, "idEvaluador", 0);
                int idEvaluado = HttpUtil.extraerInt(body, "idEvaluado", 0);
                int puntaje = HttpUtil.extraerInt(body, "puntaje", 0);
                String comentario = HttpUtil.extraerString(body, "comentario", "").trim();

                int puntosActuales = gamificacionService.registrarCalificacion(
                        idEvaluador, idEvaluado, puntaje, comentario);
                String resumenJson = gamificacionService.obtenerResumenJson(idEvaluado);
                HttpUtil.enviarJson(exchange, 200,
                        "{\"puntosActuales\":" + puntosActuales + ",\"resumen\":" + resumenJson + "}");
            } catch (IllegalArgumentException e) {
                HttpUtil.enviarJson(exchange, 400, JsonUtil.errorJson(e.getMessage()));
            } catch (Exception e) {
                HttpUtil.enviarJson(exchange, 500,
                        JsonUtil.errorJson("Error al registrar calificacion: " + e.getMessage()));
            }
        };
    }

    public HttpHandler rankingHandler() {
        return exchange -> {
            if (HttpUtil.manejarPreflight(exchange)) {
                return;
            }
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                HttpUtil.enviarJson(exchange, 405, JsonUtil.errorJson("Metodo no permitido"));
                return;
            }
            try {
                HttpUtil.enviarJson(exchange, 200, gamificacionService.obtenerRankingJson());
            } catch (Exception e) {
                HttpUtil.enviarJson(exchange, 500, JsonUtil.errorJson("Error al consultar ranking: " + e.getMessage()));
            }
        };
    }
}