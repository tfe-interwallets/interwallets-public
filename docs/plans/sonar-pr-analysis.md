# Plan: análisis de SonarQube en cada PR, sin el análisis automático de SonarCloud

**Estado:** propuesta, sin cambios de código aplicados.

## Objetivo

- Desactivar el análisis automático de SonarCloud (ya hecho por el usuario).
- Que el único analizador sea `.github/workflows/sonarqube.yml`.
- Mantener un análisis por cada PR abierta o actualizada.

## Respuesta corta

Sí, es posible. `sonarqube.yml` ya dispara en `pull_request` hacia `main`, así que cada PR a `main` se analiza. Lo que hay que cubrir son los puntos de abajo.

## Puntos a resolver

1. **Rama base sin análisis.** `sonarqube.yml` no tiene trigger de `push`, y `deploy.yml` ya no lo llama. Con el análisis automático apagado, `main` nunca se analiza. Sin ese análisis base, el "código nuevo" de cada PR no tiene referencia y el Quality Gate sobre código nuevo puede dar resultados incorrectos. Hay que agregar análisis en `push` a `main` (o volver a llamarlo desde `deploy.yml`, que es lo que dice el comentario de `sonarqube.yml` pero no está implementado).

2. **Alcance de las PR.** El trigger solo cubre PR hacia `main`. Si se usan PR hacia otras ramas, no se analizan. Hay que decidir si eso es intencional.

3. **PR desde forks.** En PR desde forks, GitHub no entrega los secrets (`SONAR_TOKEN`, `SONAR_HOST_URL`), así que el job falla. Definir si se aceptan PR de forks o si se excluyen.

4. **Decoración en la PR.** Los comentarios y el estado en la PR dependen de la integración de SonarCloud con GitHub (la app). Apagar el análisis automático no siempre la desactiva, pero hay que verificarlo en la configuración de la organización. Si no hay decoración, el resultado solo se ve como check de GitHub.

5. **Check requerido.** En branch protection de `main`, el check a requerir es el nombre del job (`Analyze with SonarQube`). Solo aparece en la lista después de la primera ejecución.

6. **Quality Gate.** La condición del gate (vulnerabilidades nuevas, rating de seguridad, etc.) se configura en SonarCloud y se asigna al proyecto. Sin un análisis de `main`, el gate no tiene baseline.

## Pasos propuestos (sin código aún)

1. Confirmar en SonarCloud que el análisis automático está apagado y que la integración con GitHub sigue activa para la decoración.
2. Definir el trigger de `main`: `push` a `main` en `sonarqube.yml`, o llamada desde `deploy.yml`. Se recomienda `push` para que el análisis de la rama base no dependa del deploy.
3. Decidir el tratamiento de PR desde forks (excluir, o aceptar con limitaciones).
4. Probar con una PR de prueba: que se analice al abrirla, al actualizarla y que el check aparezca.
5. Configurar branch protection en `main` con el check `Analyze with SonarQube`.
6. Probar el bloqueo con una vulnerabilidad de ejemplo en una PR de prueba.

## Verificación

No se puede correr GitHub Actions desde este entorno. La verificación es con las PR de prueba de los pasos 4 y 6.
