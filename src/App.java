
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Scanner;

import config.DatabaseConfig;
import dao.MatchDAO;
import dao.UsuarioDAO;
import model.Usuario;
import service.CompatibilidadService;

public class App {

    private static final String CORREO_BASE = "dvelasco@uniajc.edu.co";
    private static final String CORREO_PRUEBA = "prueba.java@uniajc.edu.co";

    public static void main(String[] args) {
        try (Connection conn = DatabaseConfig.getConnection()) {
            if (conn != null && !conn.isClosed()) {
                System.out.println("=== UNIMATCH ZURVIVAL - BACKEND JAVA + MYSQL ===");
            }

            UsuarioDAO usuarioDAO = new UsuarioDAO();
            MatchDAO matchDAO = new MatchDAO();
            CompatibilidadService compatService = new CompatibilidadService(matchDAO);

            ejecutarSuiteCompleta(usuarioDAO, matchDAO, compatService);

            try (Scanner scanner = new Scanner(System.in)) {
                boolean salir = false;
                while (!salir) {
                    System.out.println("\n--- MENÚ INTERACTIVO ---");
                    System.out.println("1. Listar usuarios activos");
                    System.out.println("2. Registrar nuevo usuario (@uniajc.edu.co)");
                    System.out.println("3. Sumar puntos a un usuario por correo");
                    System.out.println("4. Calcular y registrar match automático por correo");
                    System.out.println("5. Actualizar estado de match (PENDIENTE / ACEPTADO / RECHAZADO)");
                    System.out.println("6. Limpiar datos de prueba (" + CORREO_PRUEBA + ")");
                    System.out.println("7. Repetir suite automática");
                    System.out.println("0. Salir");
                    System.out.print("Elige una opción: ");

                    String opcion = scanner.nextLine().trim();
                    try {
                        switch (opcion) {
                            case "1" -> {
                                for (Usuario u : usuarioDAO.listarUsuariosActivos()) {
                                    System.out.println("  " + u);
                                }
                            }
                            case "2" -> {
                                System.out.print("Nombre: ");
                                String nombre = scanner.nextLine();
                                System.out.print("Correo institucional (@uniajc.edu.co): ");
                                String correo = scanner.nextLine();
                                boolean ok = usuarioDAO.registrarUsuario(nombre, correo, "hash_demo_123");
                                System.out.println("Registrado: " + ok);
                            }
                            case "3" -> {
                                System.out.print("Correo del usuario: ");
                                String correo = scanner.nextLine();
                                System.out.print("Puntos a sumar: ");
                                int pts = Integer.parseInt(scanner.nextLine().trim());
                                Usuario u = usuarioDAO.buscarPorCorreo(correo);
                                if (u != null) {
                                    usuarioDAO.sumarPuntosYActualizarNivel(u.getIdUsuario(), pts);
                                    System.out.println("Actualizado: " + usuarioDAO.buscarPorCorreo(correo));
                                } else {
                                    System.out.println("Usuario no encontrado.");
                                }
                            }
                            case "4" -> {
                                System.out.print("Correo solicitante: ");
                                Usuario u1 = usuarioDAO.buscarPorCorreo(scanner.nextLine());
                                System.out.print("Correo objetivo: ");
                                Usuario u2 = usuarioDAO.buscarPorCorreo(scanner.nextLine());
                                if (u1 != null && u2 != null) {
                                    double pct = compatService.calcularYRegistrarMatch(u1, u2);
                                    System.out.printf("Match calculado y guardado: %.2f%%%n", pct);
                                } else {
                                    System.out.println("Uno o ambos usuarios no existen.");
                                }
                            }
                            case "5" -> {
                                System.out.print("Correo usuario A: ");
                                Usuario u1 = usuarioDAO.buscarPorCorreo(scanner.nextLine());
                                System.out.print("Correo usuario B: ");
                                Usuario u2 = usuarioDAO.buscarPorCorreo(scanner.nextLine());
                                System.out.print("Nuevo estado (PENDIENTE/ACEPTADO/RECHAZADO): ");
                                String estado = scanner.nextLine();
                                if (u1 != null && u2 != null) {
                                    boolean ok = matchDAO.actualizarEstadoMatch(u1.getIdUsuario(), u2.getIdUsuario(),
                                            estado);
                                    System.out.println("Estado actualizado: " + ok);
                                } else {
                                    System.out.println("Uno o ambos usuarios no existen.");
                                }
                            }
                            case "6" -> limpiarDatosPrueba(usuarioDAO, matchDAO);
                            case "7" -> ejecutarSuiteCompleta(usuarioDAO, matchDAO, compatService);
                            case "0" -> salir = true;
                            default -> System.out.println("Opción no válida.");
                        }
                    } catch (IllegalArgumentException e) {
                        System.out.println("Validación/Entrada: " + e.getMessage());
                    }
                }
            }

        } catch (SQLException e) {
            System.err.println("Error SQL: " + e.getMessage());
        }
    }

    private static void ejecutarSuiteCompleta(UsuarioDAO usuarioDAO, MatchDAO matchDAO,
            CompatibilidadService compatService) throws SQLException {
        Usuario base = usuarioDAO.buscarPorCorreo(CORREO_BASE);
        if (usuarioDAO.buscarPorCorreo(CORREO_PRUEBA) == null) {
            usuarioDAO.registrarUsuario(
                    "Estudiante Prueba",
                    CORREO_PRUEBA,
                    "$2b$12$hashDePruebaParaEjemplo1234567890123456789012345678901");
        }
        Usuario prueba = usuarioDAO.buscarPorCorreo(CORREO_PRUEBA);

        System.out.println("\n=== 1. USUARIOS Y GAMIFICACIÓN ===");
        System.out.println("Base:   " + base);
        System.out.println("Prueba: " + prueba);
        if (prueba != null) {
            usuarioDAO.sumarPuntosYActualizarNivel(prueba.getIdUsuario(), 10);
            System.out.println("Tras +10 pts: " + usuarioDAO.buscarPorCorreo(CORREO_PRUEBA));
        }

        System.out.println("\n=== 2. COMPATIBILIDAD AUTOMÁTICA Y MATCHES ===");
        if (base != null && prueba != null) {
            double pct = compatService.calcularYRegistrarMatch(base, prueba);
            matchDAO.actualizarEstadoMatch(base.getIdUsuario(), prueba.getIdUsuario(), "ACEPTADO");
            System.out.printf("Compatibilidad calculada entre %d y %d: %.2f%%%n",
                    base.getIdUsuario(), prueba.getIdUsuario(), pct);
            for (String m : matchDAO.listarMatchesDeUsuario(base.getIdUsuario())) {
                System.out.println("  " + m);
            }
        }

        System.out.println("\n=== 3. VALIDACIONES ===");
        probarValidacion("Correo inválido",
                () -> usuarioDAO.registrarUsuario("Intruso", "alguien@gmail.com", "hash123"));
        probarValidacion("Auto-match mismo ID", () -> {
            if (base != null) {
                matchDAO.registrarOActualizarMatch(base.getIdUsuario(), base.getIdUsuario(), 95.0);
            }
        });
        probarValidacion("Porcentaje fuera de rango (150)", () -> {
            if (base != null && prueba != null) {
                matchDAO.registrarOActualizarMatch(base.getIdUsuario(), prueba.getIdUsuario(), 150.0);
            }
        });
        probarValidacion("Puntos inválidos (0)", () -> {
            if (prueba != null) {
                usuarioDAO.sumarPuntosYActualizarNivel(prueba.getIdUsuario(), 0);
            }
        });
    }

    private static void limpiarDatosPrueba(UsuarioDAO usuarioDAO, MatchDAO matchDAO) throws SQLException {
        Usuario base = usuarioDAO.buscarPorCorreo(CORREO_BASE);
        Usuario prueba = usuarioDAO.buscarPorCorreo(CORREO_PRUEBA);
        if (base != null && prueba != null) {
            boolean matchBorrado = matchDAO.eliminarMatchEntreUsuarios(base.getIdUsuario(), prueba.getIdUsuario());
            System.out.println("Match de prueba eliminado: " + matchBorrado);
        }
        boolean userBorrado = usuarioDAO.eliminarPorCorreo(CORREO_PRUEBA);
        System.out.println("Usuario de prueba eliminado: " + userBorrado);
    }

    @FunctionalInterface
    interface AccionConSQL {
        void ejecutar() throws Exception;
    }

    private static void probarValidacion(String titulo, AccionConSQL accion) {
        try {
            accion.ejecutar();
            System.out.println("  [AVISO] " + titulo + ": no lanzó excepción.");
        } catch (IllegalArgumentException e) {
            System.out.println("  [OK] " + titulo + " bloqueado -> " + e.getMessage());
        } catch (Exception e) {
            System.out.println("  [EXCEPCIÓN] " + titulo + " -> " + e.getMessage());
        }
    }
}