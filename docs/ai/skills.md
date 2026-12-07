# Catálogo de skills
**Version 1.6.0** · InterWallets · 2026-12-07

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` y `[BUG]` como referencia. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como información pendiente de verificar.

---

## 1. Alcance del catálogo

**[SPEC]**
Las skills de este catálogo están registradas en [`skills-lock.json`](../../skills-lock.json). Para instalarlas, consultá la [guía de agentes](README.md).

## 2. Arquitectura y backend

**[SPEC]**
| Skill | Para qué sirve | Cuándo usarla |
| --- | --- | --- |
| `api-design-principles` | Diseñar y revisar contratos REST y GraphQL con criterios para recursos, respuestas, errores y paginación. | Al acordar qué datos acepta una API nueva o revisar si sus operaciones devuelven errores coherentes. |
| `architecture-decision-records` | Redactar y mantener registros de decisiones de arquitectura (ADR) con su contexto, alternativas y consecuencias. | Al documentar por qué se eligió una tecnología o dejar constancia de que una decisión reemplaza a otra. |
| `architecture-patterns` | Aplicar arquitectura limpia, arquitectura hexagonal y DDD para organizar el dominio, los casos de uso y los adaptadores. | Al extraer reglas de negocio de un controlador o resolver dependencias circulares entre capas. |
| `auth-implementation-patterns` | Diseñar e implementar autenticación, gestión de sesiones y autorización con patrones como OAuth 2.0, JWT y control de acceso por roles. | Al integrar un inicio de sesión externo, gestionar la expiración de una sesión o restringir una operación según el rol. |
| `error-handling-patterns` | Representar y propagar fallos mediante excepciones o resultados explícitos, con estrategias de recuperación cuando corresponda. | Al definir cómo responde una API ante una entrada inválida o qué resultado puede devolver si falla una dependencia. |
| `java-springboot` | Implementar y revisar cambios en aplicaciones Spring Boot 3 y 4, incluidos controladores, validaciones, persistencia, clientes HTTP y configuración. | Al agregar un endpoint con entradas validadas, implementar una consulta con Spring Data o configurar un cliente HTTP. |
| `microservices-patterns` | Diseñar los límites de los servicios, su comunicación síncrona o por eventos y su comportamiento ante fallos. | Al decidir qué servicio es dueño de un dato, cuándo publicar un evento o cómo responder si otro servicio deja de estar disponible. |
| `openapi-spec-generation` | Crear y mantener especificaciones OpenAPI 3.1 a partir del código o del diseño del contrato, y validar que la implementación coincida. | Al publicar la documentación de un endpoint, comprobar que una respuesta respete el esquema o generar un cliente a partir de la especificación. |

## 3. Frontend web

**[SPEC]**
| Skill | Para qué sirve | Cuándo usarla |
| --- | --- | --- |
| `modern-javascript-patterns` | Aplicar patrones de JavaScript moderno para organizar módulos, transformar colecciones y manejar operaciones asíncronas. | Al migrar de callbacks a promesas o simplificar cómo se transforman los datos para una tabla. |
| `modern-web-guidance` | Buscar guías de la plataforma web sobre HTML, CSS y JavaScript del navegador, con datos de compatibilidad y alternativas para navegadores sin soporte. | Al inicio de un cambio de interfaz o lógica del navegador, por ejemplo antes de implementar un diálogo, validar un formulario o elegir una API web. |
| `next-bundle-optimizer` | Analizar con las herramientas de Next.js qué módulos y dependencias se cargan en el navegador al abrir una ruta, y detectar qué se puede reducir o aplazar. | Cuando una página tarda en abrirse, aparecen dependencias duplicadas o un módulo pesado podría cargarse recién al usarlo. |
| `next-dev-loop` | Verificar el comportamiento de una aplicación Next.js en ejecución combinando el diagnóstico de `/_next/mcp` con observaciones en el navegador mediante `agent-browser`. | Después de cambiar una ruta, un formulario o una acción de servidor. Requiere Next.js 16.3 o superior con Turbopack, `next dev` en ejecución y `agent-browser` 0.31.1 o superior. |
| `nextjs-app-router-patterns` | Diseñar aplicaciones con App Router, incluidos layouts, enrutamiento, componentes de servidor, streaming y caché de datos. | Al migrar desde Pages Router, decidir qué componentes ejecuta el servidor o mostrar partes de una página mientras llegan los datos. |
| `react-modernization` | Planificar actualizaciones de React y migrar código existente a patrones como componentes de función, hooks y renderizado concurrente. | Al actualizar la versión de React, convertir componentes de clase o aplicar cambios repetitivos con codemods. |
| `react-state-management` | Elegir cómo representar el estado compartido de React y cómo sincronizar los datos del servidor con herramientas como Zustand o TanStack Query. | Al compartir filtros entre pantallas, actualizar una lista tras guardar o mostrar un cambio antes de que la API lo confirme. |
| `responsive-design` | Construir interfaces adaptables con CSS Grid, Flexbox, consultas de contenedor y escalas fluidas de tipografía y espaciado. | Al adaptar un listado a distintas pantallas o hacer que una tarjeta cambie de distribución según el espacio que tiene disponible. |
| `shadcn` | Gestionar proyectos y componentes de `shadcn/ui`, desde la configuración y los registros hasta la incorporación, composición y actualización de componentes. | Al inicializar un proyecto con un preset, buscar un diálogo en un registro o adaptar un formulario de `shadcn/ui`. |
| `typescript-advanced-types` | Modelar relaciones entre tipos con genéricos, tipos condicionales y mapeados, y comprobar que se infieran correctamente. | Al tipar respuestas que varían según la operación o diseñar un componente reutilizable que deduce el tipo de sus datos. |
| `vercel-react-best-practices` | Aplicar las pautas de rendimiento de Vercel para React y Next.js sobre carga de datos, tamaño de paquetes y renderizado. | Al detectar solicitudes independientes que se ejecutan en serie, un componente que se renderiza de más o una dependencia que pesa en la carga inicial. |

## 4. Diseño de interfaces y animación

**[SPEC]**
| Skill | Para qué sirve | Cuándo usarla |
| --- | --- | --- |
| `animate` | Implementar una animación según su propósito, duración y curva, contemplando interrupciones y movimiento reducido. | Al definir cómo cambia una diapositiva del carrusel si la persona avanza otra vez durante la transición. |
| `animation-vocabulary` | Identificar el nombre de un efecto de movimiento web a partir de una descripción o un ejemplo. | Cuando necesitás nombrar el efecto de entrada de un panel o describir el rebote al llegar al final de un desplazamiento. |
| `ask-emil` | Recomendar una skill o una secuencia breve de la colección de Emil Kowalski según la etapa y el problema de diseño. | Pedila por nombre cuando no esté claro si conviene explorar variantes, elegir una biblioteca o revisar una interfaz existente. |
| `better-typography` | Ajustar cómo se presenta el texto mediante la escala tipográfica, el espaciado, los saltos de línea, el truncado y las funciones de la fuente. | Al corregir títulos con saltos de línea incómodos, textos que se cortan o cifras que se desplazan en una tabla cuando cambian de valor. |
| `design-system-patterns` | Diseñar la estructura de un sistema de diseño con tokens, temas y convenciones para una biblioteca de componentes. | Al unificar los colores de éxito y error en varios componentes, agregar un tema oscuro o definir tokens comunes para tipografía y espaciado. |
| `design-taste-frontend` | Diseñar y pulir sitios web a partir de su propósito, con jerarquía visual, textos concretos, recursos visuales pertinentes y revisión en el navegador. | Al revisar la composición y los textos de una página pública de presentación del prototipo. También al rediseñar un sitio cuya estructura se siente genérica. |
| `emil-design-eng` | Aplicar criterios de diseño de interacción a componentes, incluidos estados al pulsar, tiempos de respuesta, transiciones y gestos. | Al pulir varios detalles de un componente, como el estado de un botón al pulsarlo y el tiempo que tarda en aparecer su ayuda contextual. |
| `high-end-visual-design` | Diseñar interfaces con una estética sobria, contraste suave, espaciado generoso y animaciones de resorte. | Pedila por nombre para explorar ese estilo en una pantalla de bienvenida o en una página de presentación. |
| `impeccable` | Diseñar y mejorar interfaces web y móviles a partir del contexto del producto. Ofrece guías para planificar la experiencia, revisar la usabilidad y auditar la implementación. | Al planificar una pantalla con `shape`, revisar su usabilidad con `critique` o evaluar accesibilidad, rendimiento y adaptación a distintos tamaños con `audit`. |
| `learn-taste` | Proponer reglas reutilizables a partir de correcciones de diseño expresadas durante una sesión, y documentarlas cuando se aprueban. | Pedila por nombre al cerrar una revisión si querés registrar en `DESIGN.md` por qué se aprobó una corrección recurrente. |
| `minimalist-ui` | Diseñar interfaces con estética editorial minimalista, jerarquía tipográfica, paleta monocromática cálida y tarjetas planas. | Pedila por nombre para simplificar un panel con demasiados elementos visuales o dar prioridad al contenido en una página editorial. |
| `pick-ui-library` | Recomendar una biblioteca de interfaz de una lista seleccionada tras revisar qué dependencias ya usa el proyecto. | Pedila por nombre antes de elegir una biblioteca para gráficos, notificaciones o interacciones de arrastrar y soltar. |
| `prototype` | Construir variantes interactivas en un entorno aislado y compararlas con un selector visual. | Pedila por nombre para probar distintas formas de navegar hacia un detalle o comparar dos distribuciones antes de implementar una pantalla. |
| `review-animations` | Revisar animaciones de una interfaz en el código y señalar problemas de duración, curvas, interrupciones, rendimiento o movimiento reducido. | Pedila por nombre al revisar la entrada y salida de un panel o cuando repetir una interacción deja una transición a medias. |
| `svg-design` | Crear y editar iconos e ilustraciones SVG conservando sus proporciones al cambiar de tamaño. | Al adaptar una ilustración de estado vacío a la paleta de InterWallets para reutilizarla en escritorio y móvil. |
| `tailwind-design-system` | Implementar un sistema de diseño en Tailwind CSS v4 con tokens configurados en CSS, temas y componentes reutilizables. | Al compartir variantes de botones, definir un tema oscuro o migrar la configuración de un sistema de diseño de Tailwind v3 a v4. |
| `web-component-design` | Diseñar APIs y patrones de composición para componentes reutilizables en React, Vue y Svelte. | Al crear una tarjeta que muestra contenidos distintos o diseñar cómo se combinan las partes de un selector reutilizable. |
| `web-typography` | Seleccionar y combinar familias tipográficas para la web, definir jerarquías adaptables y optimizar la carga de fuentes. | Al elegir fuentes para títulos y texto corrido, definir una escala que se adapte al tamaño de pantalla o reducir el peso de las fuentes que descarga el navegador. |

## 5. Base de datos

**[SPEC]**
| Skill | Para qué sirve | Cuándo usarla |
| --- | --- | --- |
| `database-migration` | Planificar y ejecutar cambios de esquema o de datos con estrategias de compatibilidad, despliegue gradual y reversión. | Al agregar una columna obligatoria a una tabla con datos, transformar registros existentes o mover datos entre bases. |
| `postgresql-table-design` | Diseñar y revisar esquemas PostgreSQL mediante criterios para tipos, claves, restricciones, índices y particiones. | Al garantizar que una combinación de campos sea única, elegir cómo guardar datos semiestructurados o decidir si conviene particionar una tabla. |
| `sql-optimization-patterns` | Analizar planes de ejecución y optimizar consultas SQL mediante índices, cambios en las consultas y mediciones de rendimiento. | Cuando una consulta tarda en responder y necesitás ver con `EXPLAIN` dónde se concentra el costo, o cuando ese costo crece con el volumen de datos. |

## 6. Calidad, pruebas y accesibilidad

**[SPEC]**
| Skill | Para qué sirve | Cuándo usarla |
| --- | --- | --- |
| `accessibility-compliance` | Implementar patrones de accesibilidad basados en WCAG 2.2, con HTML semántico, navegación por teclado, manejo del foco y soporte para lectores de pantalla. | Al construir un diálogo operable con teclado o hacer que un lector de pantalla anuncie los errores de un formulario. |
| `break-ui` | Probar una interfaz con casos extremos plausibles, compararlos con los datos habituales y reportar qué falla y cómo corregirlo. | Al revisar si una pantalla sigue funcionando con textos muy largos, valores muy grandes, campos ausentes o listas vacías. |
| `code-review-excellence` | Estructurar revisiones de código y comunicar hallazgos con su prioridad, impacto y una sugerencia concreta. | Al revisar un PR con escenarios de error sin cobertura o acordar con el equipo qué revisar antes de aprobar un cambio. |
| `e2e-testing-patterns` | Crear y mantener pruebas de extremo a extremo con Playwright o Cypress y diagnosticar fallos intermitentes. | Al comprobar que un usuario puede completar un formulario y ver la confirmación, o investigar por qué esa prueba falla solo en CI. |
| `wcag-audit-patterns` | Auditar una interfaz según WCAG 2.2 con comprobaciones automáticas y manuales, y documentar hallazgos y correcciones. | Al evaluar un flujo completo antes de una entrega o volver a comprobar una barrera de accesibilidad después de corregirla. |

## 7. Git, monorepo y herramientas del equipo

**[SPEC]**
| Skill | Para qué sirve | Cuándo usarla |
| --- | --- | --- |
| `changelog-automation` | Automatizar notas de versión y changelogs a partir de commits y PR, con la estructura de Keep a Changelog. | Al publicar una versión o generar las notas de cada entrega a partir del historial del repositorio. |
| `conventional-commit` | Preparar y validar mensajes de commit según Conventional Commits, con tipo, ámbito opcional y descripción. | Al redactar un mensaje de commit o preparar el mensaje del squash de un PR según el [flujo de Git](../git-workflow.md). |
| `docker-patterns` | Configurar y revisar entornos de desarrollo con Docker y Compose, incluidas redes, volúmenes y seguridad de contenedores. También cubre pruebas de instaladores en contenedores. | Al conectar dos servicios en local, configurar un volumen persistente o probar un instalador en varias distribuciones de Linux. |
| `file-conversion` | Convertir archivos locales de imagen, audio, video, documentos o datos con herramientas disponibles, preservando el original y verificando el resultado. | Al pasar un diagrama de SVG a PNG para incluirlo en un documento o adaptar un video a un formato aceptado por la plataforma de entrega. |
| `git-advanced-workflows` | Resolver tareas avanzadas de historial y ramas con rebase, cherry-pick, bisect, worktrees y reflog. | Al localizar el commit que introdujo una regresión, aplicar una corrección a otra rama o recuperar un commit que ya no está en la rama. |
| `github-actions-templates` | Crear workflows reutilizables de GitHub Actions para pruebas, compilaciones, despliegues y otras tareas de CI/CD. | Al ejecutar comprobaciones en cada PR, reutilizar un proceso de compilación o configurar un despliegue que requiera aprobación. |
| `monorepo-management` | Organizar proyectos, paquetes compartidos y tareas de un monorepo con herramientas como Nx, Turborepo y pnpm workspaces. | Al reunir aplicaciones que se mantienen en repositorios separados o agregar un paquete que comparten varios proyectos. |
| `multi-stage-dockerfile` | Crear Dockerfiles de varias etapas para separar la compilación de la ejecución, reutilizar la caché y construir imágenes finales más pequeñas. | Al mover el compilador y las dependencias de desarrollo a una etapa anterior o mejorar el orden de las capas para acelerar compilaciones. |
| `nx-workspace-patterns` | Configurar en Nx los límites entre proyectos, la caché y la ejecución de tareas según los cambios detectados. | Al limitar dependencias entre módulos, compartir resultados de compilación en CI o ejecutar `nx affected` para validar los proyectos afectados por un PR. |

## 8. Documentación y conocimiento

**[SPEC]**
| Skill | Para qué sirve | Cuándo usarla |
| --- | --- | --- |
| `grounded-vault` | Mantener una wiki en Markdown que enlaza sus afirmaciones con las fuentes originales y usa Git para detectar qué páginas pueden haber quedado desactualizadas. | Al sintetizar actas, ADR o resultados de pruebas en una wiki, o identificar qué páginas revisar cuando cambia el código que describen. |
| `hads` | Redactar, adaptar y revisar documentación técnica en Markdown con instrucciones de lectura y etiquetas para hechos, contexto, fallos verificados e información pendiente. | Al escribir una guía técnica, adaptar un README a HADS o verificar que un fallo documentado incluya síntoma, causa y corrección. |

## 9. Historial de cambios

**[NOTE]**
- 1.6.0 · Incorpora `animate` al flujo de diseño de animaciones.
- 1.5.0 · Incorpora `svg-design` al catálogo de diseño de interfaces.
- 1.4.0 · Incorporación de `better-typography`, `impeccable` y `web-typography` en diseño de interfaces y animación.
- 1.3.0 · Incorporación de `hads` y `grounded-vault` en la sección de documentación y conocimiento.
- 1.2.0 · Utilidad y casos de uso contrastados con los SKILL.md instalados.
- 1.1.1 · Ejemplos de uso aplicables a distintas tareas del proyecto.
- 1.1.0 · Incorporación de 30 skills y secciones de diseño de interfaces, calidad y accesibilidad.
- 1.0.0 · Catálogo organizado por tipo de tarea, con ejemplos de InterWallets.
