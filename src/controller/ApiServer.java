package controller;

import com.sun.net.httpserver.HttpServer;
import dao.ChatPrivadoDAO;
import dao.GrupoDAO;
import dao.MatchDAO;
import dao.TutoriaDAO;
import dao.UsuarioDAO;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;
import service.GamificacionService;
import service.UsuarioService;

public class ApiServer {

    public static void main(String[] args) throws IOException {
        int puerto = 8080;

        UsuarioDAO usuarioDAO = new UsuarioDAO();
        MatchDAO matchDAO = new MatchDAO();
        GrupoDAO grupoDAO = new GrupoDAO();
        TutoriaDAO tutoriaDAO = new TutoriaDAO();
        ChatPrivadoDAO chatPrivadoDAO = new ChatPrivadoDAO();

        try {
            tutoriaDAO.asegurarTablaSolicitudTutoria();
        } catch (Exception e) {
            System.err.println("Advertencia al verificar tabla solicitud_tutoria al iniciar: " + e.getMessage());
            e.printStackTrace();
        }
        chatPrivadoDAO.asegurarTablasChatPrivado();

        UsuarioService usuarioService = new UsuarioService(usuarioDAO);
        GamificacionService gamificacionService = new GamificacionService();

        AuthController authController = new AuthController(usuarioService);
        UsuarioController usuarioController = new UsuarioController();
        MatchController matchController = new MatchController(matchDAO);
        GrupoController grupoController = new GrupoController(grupoDAO);
        TutoriaController tutoriaController = new TutoriaController(tutoriaDAO);
        ChatPrivadoController chatPrivadoController = new ChatPrivadoController(chatPrivadoDAO);
        GamificacionController gamificacionController = new GamificacionController(gamificacionService);
        AdminAsignaturaController adminAsignaturaController = new AdminAsignaturaController();

        HttpServer server = HttpServer.create(new InetSocketAddress(puerto), 0);

        server.createContext("/api/login", authController.loginHandler());
        server.createContext("/api/registro", authController.registroHandler());
        server.createContext("/api/perfil", usuarioController.perfilHandler());
        server.createContext("/api/matches", matchController.matchesHandler());
        server.createContext("/api/grupos", grupoController.gruposHandler());
        server.createContext("/api/mensajes", grupoController.mensajesHandler());
        server.createContext("/api/tutorias", tutoriaController.tutoriasHandler());
        server.createContext("/api/tutorias/solicitud", tutoriaController.solicitudesHandler());
        server.createContext("/api/admin/tutorias", tutoriaController.adminTutoriasHandler());
        server.createContext("/api/chat-privado", chatPrivadoController.chatsHandler());
        server.createContext("/api/chat-privado/mensajes", chatPrivadoController.mensajesPrivadosHandler());
        server.createContext("/api/gamificacion/resumen", gamificacionController.resumenHandler());
        server.createContext("/api/gamificacion/calificar", gamificacionController.calificarHandler());
        server.createContext("/api/gamificacion/ranking", gamificacionController.rankingHandler());
        server.createContext("/api/admin/usuarios", usuarioController.adminUsuariosHandler());
        server.createContext("/api/admin/asignaturas", adminAsignaturaController.asignaturasHandler());

        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        System.out.println("Servidor API corriendo en http://localhost:" + puerto);
    }
}