# UniMatch Zurvival

> *"Encuentra personas que te ayudarán a sobrevivir el semestre"*

Plataforma web académica orientada a fortalecer el aprendizaje colaborativo y la creación de redes de apoyo entre estudiantes universitarios mediante un sistema de compatibilidad (*match*) basado en asignaturas, habilidades, disponibilidad horaria y metas de estudio, integrado con grupos de estudio, chat, gestión de tutorías/recursos y gamificación.

Proyecto integrador de **Base de Datos**, **Programación** e **Ingeniería de Software** — **Institución Universitaria Antonio José Camacho (UNIAJC / UNICAMACHO)**, Facultad de Ingenierías, Programa Académico Tecnología de Sistemas de la Información (2026).

---

## Equipo, aportes y créditos

Proyecto desarrollado en equipo como proyecto integrador académico y publicado en este repositorio de GitHub por **Deiby Alexander Velasco Coral**.

### Aportes del equipo
* **Deiby Alexander Velasco Coral:** desarrollo principal del backend en Java (`api`, `com`, `config`, `dao`, `servicio`, `util`), lógica de negocio, endpoints REST, integración con MySQL y gestión del proyecto en GitHub.
* **Daniel Alejandro Dorado Guampe:** modelado y diseño de la base de datos en MySQL (`unimatch`), sentencias/consultas CRUD en MySQL Workbench, entidades de datos (`modelo`, `dto`) y apoyo en la estructura técnica.
* **Nharalyt Guzmán Chilito:** diseño de interfaz web (`login.html`, `dashboard.html`), estilos CSS, lógica en JavaScript (`sessionStorage` y consumo de `API_BASE_URL`), mockups y apoyo en la documentación.

### Docentes / Asesores
* **Andrés Camilo Peláez**
* **Silvia Moreno Roa**
* **Leidy Milena Bustamante**
* **Gabriel Perez Moreno**

---

## Contexto y propuesta de valor

En la vida universitaria, la información sobre disponibilidad horaria, asignaturas inscritas y fortalezas académicas suele estar dispersa en chats informales o grupos poco estructurados, lo que dificulta encontrar compañeros compatibles, conformar equipos de trabajo y recibir apoyo oportuno en materias complejas.

**UniMatch Zurvival** combina dinámicas de compatibilidad académica con colaboración estudiantil y gamificación (puntos, niveles e insignias) para fomentar la cooperación, reducir el aislamiento académico y apoyar la permanencia estudiantil dentro de la comunidad UNIAJC.

---

## Jerarquía de roles y permisos

El panel (`dashboard.html`) adapta las vistas disponibles según el rol del usuario autenticado (`idRol` / `id_rol` en la tabla `USUARIO`):

* **Estudiante (`id_rol = 1`):**
  * **Perfil y disponibilidad:** consulta y actualización de carrera, semestre, biografía/metas, disponibilidad horaria, habilidades y asignaturas.
  * **Compatibilidad (Match):** exploración de compañeros activos, envío de solicitudes de estudio y gestión de solicitudes recibidas (`ACEPTADO`, `PENDIENTE`, `RECHAZADO`).
  * **Grupos y chat:** creación de grupos de estudio (asignatura, nombre, cupo máximo), unión a grupos y mensajería grupal.
  * **Puntos y calificaciones:** consulta de resumen personal (puntos, nivel, insignias, promedio), emisión de calificaciones a compañeros (1 a 5 estrellas, 10 pts por estrella) y revisión del ranking general.
  * **Configuración:** preferencias de visualización (claro / alto contraste), recordatorios y avisos de privacidad.

* **Tutor (`id_rol = 2`):**
  * Incluye todas las secciones y permisos del **Estudiante**.
  * **Tutorías y recursos:** programación de sesiones de tutoría (asignatura, fecha/horario, tema) y publicación de materiales o enlaces de apoyo académico.

* **Administrador (`id_rol = 3`):**
  * Incluye todas las secciones y permisos del **Estudiante** y del **Tutor**.
  * **Moderación de usuarios:** creación o actualización de cuentas, cambio de roles (`1`, `2`, `3`), activación/inactivación (`activo = 1` o `0`) y eliminación de registros en la base de datos.
  * **Catálogo y supervisión:** gestión de asignaturas del catálogo (`codigo_materia`, `nombre_materia`, `semestre`, `creditos`) y supervisión general.

---

## Arquitectura y tecnologías

* **Frontend:** HTML5, CSS3 y JavaScript (Vanilla JS) en páginas como `login.html` y `dashboard.html`, desplegables en entornos web/estáticos como Netlify. La sesión activa se guarda en `sessionStorage` bajo la clave `unimatch_usuario`.
* **Backend / API REST:** servicio conectado mediante `API_BASE_URL` (por ejemplo, `https://htst658q-8080.use2.devtunnels.ms`) para operar sobre los datos persistentes.
* **Base de datos relacional:** MySQL (`unimatch`, motor `InnoDB`), administrada con MySQL Workbench y control de versiones en GitHub.

---

## Modelo de datos (`unimatch`)

El esquema relacional organiza la información de usuarios, perfiles, compatibilidad, colaboración, tutorías y gamificación:

* **Identidad, roles y perfil:** `ROL`, `USUARIO` (con `correo_inst` institucional `@uniajc.edu.co`, `contrasena_hash` con BCrypt, `puntos`, `nivel`, `activo`), `PERFIL_ACADEMICO`, `DISPONIBILIDAD`.
* **Catálogos y relaciones:** `ASIGNATURA`, `HABILIDAD`, `USUARIO_ASIGNATURA` (`rol_en_materia`), `USUARIO_HABILIDAD` (`nivel`).
* **Compatibilidad y grupos:** `MATCH_COMPATIBILIDAD` (`id_usuario_1`, `id_usuario_2`, `porcentaje_compatibilidad`, `estado`), `GRUPO_ESTUDIO`, `MIEMBRO_GRUPO`, `MENSAJE`.
* **Tutorías y gamificación:** `TUTORIA`, `RECURSO`, `CALIFICACION` (puntaje entre 1 y 5, comentario), `INSIGNIA`, `USUARIO_INSIGNIA`.

---

## Ejemplo de sentencias CRUD en MySQL

```sql
USE unimatch;

-- CREATE: Registrar un usuario
INSERT INTO USUARIO (nombre, correo_inst, contrasena_hash, id_rol, activo)
VALUES ('Deiby Velasco', 'dvelasco@uniajc.edu.co', '$2b$12$e8374d6c827364e82d712e', 1, 1);

-- READ: Consultar usuario y perfil académico
SELECT u.id_usuario, u.nombre, u.correo_inst, u.id_rol, u.puntos, u.nivel, u.activo,
       p.carrera, p.semestre, p.biografia
FROM USUARIO u
LEFT JOIN PERFIL_ACADEMICO p ON u.id_usuario = p.id_usuario
WHERE u.correo_inst = 'dvelasco@uniajc.edu.co';

-- UPDATE: Actualizar rol o puntaje/nivel
UPDATE USUARIO
SET id_rol = 3, puntos = 25, nivel = 2
WHERE correo_inst = 'dvelasco@uniajc.edu.co';

-- DELETE: Eliminar un grupo de estudio creado por su líder
DELETE FROM GRUPO_ESTUDIO
WHERE id_grupo = 1 AND id_lider = 1;
```

---

## Endpoints consumidos por el panel

* **Perfil:** `GET /api/perfil?idUsuario=...`, `PUT /api/perfil`
* **Compatibilidad:** `GET /api/matches?idUsuario=...`, `POST /api/matches`, `PUT /api/matches`
* **Grupos y chat:** `GET /api/grupos?idUsuario=...`, `POST /api/grupos`, `PUT /api/grupos`, `GET /api/mensajes?idGrupo=...`, `POST /api/mensajes`
* **Gamificación:** `GET /api/gamificacion/resumen?idUsuario=...`, `GET /api/gamificacion/ranking`, `POST /api/gamificacion/calificar`
* **Administración:**
  * **Usuarios:** `GET /api/admin/usuarios`, `POST /api/admin/usuarios`, `PUT /api/admin/usuarios`, `DELETE /api/admin/usuarios?idUsuario=...`
  * **Asignaturas:** `GET /api/admin/asignaturas`, `POST /api/admin/asignaturas`, `DELETE /api/admin/asignaturas?idAsignatura=...`

---

## Marco normativo y privacidad

El tratamiento de datos personales de los usuarios (como nombres, correos institucionales, información académica y calificaciones) se enmarca en la normativa colombiana de protección de datos, incluyendo la **Ley 1581 de 2012**, el **Decreto 1377 de 2013** y la **Ley 1266 de 2008**, contemplando principios de autorización, confidencialidad, actualización y rectificación de la información.

---

## Puesta en marcha

1. **Base de datos y servicio API:**
   * Crea y ejecuta el esquema de la base de datos `unimatch` en MySQL.
   * Inicia el servicio backend y comprueba que la constante `API_BASE_URL` en el frontend apunte a su URL activa.
2. **Roles y sesión:**
   * Verifica los valores de `id_rol` (`1 = Estudiante`, `2 = Tutor`, `3 = Administrador`) en la tabla `USUARIO`.
   * Cada vez que cambie el rol de un usuario en MySQL, cierra sesión y vuelve a iniciar sesión para actualizar `sessionStorage`.
3. **Frontend:**
   * Publica los archivos de interfaz (`login.html`, `dashboard.html` y recursos estáticos) en tu servidor o en Netlify.