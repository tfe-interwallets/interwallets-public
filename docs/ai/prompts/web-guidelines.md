# Reglas comunes para los prompts de la web

**Version 1.0.0** · InterWallets · 2026-12-07

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` antes de usar este documento. Consultá los bloques `[NOTE]` para ver el contexto o el historial.

---

## 1. Contexto que debe leer el agente

**[SPEC]**
Estas fuentes establecen el alcance de la pantalla.

- Leé las instrucciones del repositorio y de `apps/web`, el alcance del producto y las guías pertinentes. [AGENTS.md](../../../AGENTS.md) · [Instrucciones de la web](../../../apps/web/AGENTS.md) · [PRODUCT.md](../../../PRODUCT.md) · [Estructura](../../repository-structure.md) · [Flujo de Git](../../git-workflow.md)
- Consultá los capítulos 3 y 4 de la entrega revisada del TFM para entender el alcance y la evaluación. Consultá el registro de propuestas para distinguir lo aprobado de lo pendiente. TFM de Interwallets (documento interno del equipo) · [Propuestas de diseño](../../design-validation-proposals.md)
- Abrí el archivo de Pencil con su MCP y revisá la pantalla, sus estados y los componentes que reutiliza. Verificá el ancho y alto de los cuatro marcos de referencia. [Diseño de Interwallets](../../../design/interwallets.pen)

**[NOTE]**
El prototipo académico es para personas en Argentina que usan varias billeteras virtuales y para quienes evalúan el TFM con cuentas de prueba. Los datos y proveedores de la demo son sintéticos.

## 2. Implementación y estilo

**[SPEC]**
Estas reglas se aplican al código y al diseño de la web.

- Es obligatorio usar `tailwind-design-system` con Tailwind CSS v4 y `shadcn` con Base UI. Reutilizá la paleta clara, los componentes y los recursos existentes. Usá utilidades de Tailwind y recurrí a CSS con la convención SUIT CSS solo para lo que no se pueda expresar con utilidades. [SUIT CSS](https://suitcss.github.io/)
- Es obligatorio usar `responsive-design` y `accessibility-compliance`. Respetá Pencil hasta donde permita la web, incluidos foco, estados, tipografía y espaciado. Comprobá teclado, contraste, textos largos y pantallas más anchas que el marco de escritorio. Usá `high-end-visual-design`, `impeccable` y `design-taste-frontend` para revisar el acabado sin apartarte del diseño aprobado.
- Reutilizá App Router, el grupo `(private)`, el layout compartido y las View Transitions ya configuradas. Usá `nextjs-app-router-patterns`, `next-dev-loop` y `modern-web-guidance` para los cambios de rutas, navegador y transiciones.
- Conservá nombres en inglés para rutas, archivos, carpetas, clases y variables. Escribí los textos de la pantalla, comentarios y documentación en español. Separá la vista, los componentes, los datos simulados y la lógica cuando cada parte tenga una responsabilidad diferente.
- Usá TypeScript y los patrones de `typescript-advanced-types`, `modern-javascript-patterns`, `react-modernization` y `vercel-react-best-practices`. Modelá los distintos resultados de una operación con tipos explícitos. Usá estado local por defecto. Si hace falta estado global, usá Zustand con `react-state-management`.
- Es obligatorio usar MSW para las consultas y operaciones simuladas. Reutilizá el worker, agregá handlers tipados y prepará escenarios reproducibles. Mantené las credenciales reales, el dinero real y los servicios de producción fuera de la demo. [Mock Service Worker](https://mswjs.io/)

## 3. Animaciones y planificación

**[SPEC]**
Aplicá las skills según los cambios que pida la tarea.

- Si la tarea agrega una animación, identificá su propósito con `animation-vocabulary` y seguí el flujo de Emil con `prototype`, `animate`, `break-ui` y `review-animations`. Usá `learn-taste` si hace falta registrar una corrección aprobada. Conservá el foco y respetá el movimiento reducido. Reutilizá Motion para contadores y Swiper para el carrusel de Acceso cuando el alcance lo requiera.
- Si hay decisiones de producto o diseño que cambian el alcance, usá `superpowers:brainstorming` y pregúntame lo necesario antes de decidirlas. Para un flujo de varias partes, usá `superpowers:writing-plans` y `superpowers:executing-plans`. [Catálogo y restauración de skills](../README.md)

## 4. Verificación y límites

**[SPEC]**
El prompt define el alcance de la entrega y la verificación.

- Revisá `git status` y el estado de la rama antes de empezar. Partí de `main` actualizada cuando haya que crear una rama y respetá el trabajo previo del equipo. Trabajá en `apps/web` y en Pencil solo si el prompt pide cambios de diseño. Usá pnpm y mantené sincronizado el lockfile si agregás una dependencia de la web.
- Es obligatorio usar `playwright-cli` para probar el recorrido y contrastar la pantalla en escritorio, laptop, tablet y móvil. Guardá capturas, scripts temporales y registros fuera del repositorio. No agregues archivos de pruebas unitarias, de integración o e2e en estas tareas. [Playwright CLI](../playwright-cli.md)
- Corré ESLint, Prettier, TypeScript y el build estándar de la web. Entregá el resumen de los estados comprobados y de cualquier limitación que siga pendiente. No hagas commits ni push salvo que se pida expresamente.

## Historial de cambios

**[NOTE]**
1.0.0 · Reglas reutilizadas de Acceso, Layout y Saldos.
