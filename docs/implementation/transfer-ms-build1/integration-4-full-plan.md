# Integración 4 · Plan de implementación por fases
**Version 0.3.0** · InterWallets · 2026-12-15 · Fase 6.1

---

## AI READING INSTRUCTION

Leé `[SPEC]` para identificar el alcance y los criterios acordados y `[BUG]` para fallos verificados. Usá `[NOTE]` como contexto y tratá `[?]` como propuesta o dependencia pendiente de validar. Consultá el [informe de verificación](integration-4-verification.md) para conocer los resultados locales y sus límites.

[Análisis previo](integration-4-front-simulators-spec-analysis.md) · [Especificación](integration-4-transfer-service-spec.md) · **Plan por fases** · [Matriz de requisitos](integration-4-requirements-gap-analysis.md)

---

## 1. Contexto y avance

**[SPEC]**
La etapa 0 entrega documentación. Las fases siguientes se limitan a [transfer-service](../../../apps/backend/transfer-service/).

**[NOTE]**
Java 25, Spring Boot 4.0.10, Web MVC, JPA, Flyway, PostgreSQL, Spring Cloud Stream Kafka y Testcontainers. Conservar inyección por constructor, DTO en `api`, casos de uso y puertos en `application`, reglas en `domain` y adaptadores en `infrastructure`. Usar `common-security` y `common-model` sin modificarlos.

| Fase | Estado | Evidencia local |
| --- | --- | --- |
| 0 | Documentada | Análisis, contrato, plan y matriz |
| 1 | `a7926b6` | Pruebas MVC del contrato y separación de la demo |
| 2 | `08add46` | Persistencia e idempotencia con PostgreSQL |
| 3 | `7c9e2e4` | Débito, crédito y devolución con dobles |
| 4 | `99cac30` | Recuperación y verificación manual y automática |
| 5 | `48451bc` | Publicación en Kafka aislado y reenvío con identidad estable |
| 6 | Verificación local | [Resultados, reproducción y dependencias externas](integration-4-verification.md) |

## 2. Fase 0 · Documentación

**[SPEC]**
Revisar el análisis, el contrato, las fases y la matriz de requisitos. Mantener intactos el TFM y el código.

## 3. Fase 1 · Contrato y pruebas de compatibilidad

**[SPEC]**
Caracterizar `TransferController`, `TransferResponses` y `MockTransferStore` con pruebas MVC. Mantener la demo con una opción local como hizo Query. Inyectar dobles de Integration solo en pruebas. Nunca recurrir al mock por una caída. Verificar rutas, cabeceras, permisos y las tres respuestas visibles. La opción de configuración debe conservar la demo activa por defecto hasta validar las dependencias.

## 4. Fase 2 · Persistencia e idempotencia

**[NOTE]**
Se conservó V1. V2 guarda el sujeto JWT como texto y los identificadores de cuenta y orden como UUID. También incorpora la compensación, las reservas y la secuencia del Outbox. V3 conserva el rechazo, V4 la información necesaria para recuperar la orden y V5 las reservas de publicación.

**[SPEC]**
- Probar PostgreSQL real con Testcontainers. Forzar un fallo durante el alta y comprobar que no quedan filas parciales.
- Someter la misma clave a peticiones paralelas y verificar una orden y un solo evento inicial.
- Reutilizar la clave con otro importe no puede iniciar un segundo débito.

## 5. Fase 3 · Ejecución con proveedores de prueba

**[SPEC]**
- Implementar validación de cuentas y dinero, débito, crédito y compensación con puertos locales.
- Simular respuestas definitivas e inciertas antes y después de aplicar cada operación. Verificar saldo total al finalizar, una sola devolución y aislamiento por usuario.
- No inferir fondos suficientes de una lectura previa sin control atómico del proveedor.

## 6. Fase 4 · Consulta y recuperación

**[SPEC]**
- Compartir la lógica de `/check` y la tarea periódica.
- Probar interrupciones en cada etapa, carrera entre consultas, reservas vencidas, espera prolongada y respuestas tardías con un reloj controlado.
- La consulta manual no reinicia los intentos ni duplica la ejecución.

## 7. Fase 5 · Publicación y recuperación de eventos

**[SPEC]**
- Completar `OutboxPublisher` y el repositorio local con reserva por lote, orden por transferencia, acuse de Kafka y reintento.
- Reutilizar `transferEvents-out-0`. Verificar la activación del binding en el perfil de pruebas.
- Evitar dos publicadores independientes para la misma fila.
- Probar los siete eventos con Kafka aislado, reinicios y pérdida del acuse.

## 8. Fase 6 · Verificación y cierre

**[SPEC]**
Con Docker disponible, ejecutar desde la raíz los comandos del módulo y los del [README](../../../README.md) con el pnpm fijado en `package.json`.

```powershell
./gradlew.bat :backend:transfer-service:test
./gradlew.bat :backend:transfer-service:build
pnpm exec nx show projects
pnpm lint
pnpm format:check
pnpm typecheck
pnpm build
```

**[SPEC]**
Adjuntar resultados por escenario, informes y riesgos. No desplegar ni habilitar escrituras externas sin coordinación.

### Fase 6.1 · Revisión previa a la primera PR

**[NOTE]**
La actualización a `65a6788` conserva la demo. La migración repetible `R__restore_pending_transfer_checks.sql` se ejecuta después de las versiones disponibles, sin modificar sus sumas de comprobación ni ocupar los números de la integración. El filtro sobre fechas nulas preserva los plazos ya programados. Se incorporaron pruebas de migración, reenvío, dominio, configuración y pérdida de reservas del Outbox.

El historial completo en la respuesta de verificación se mantiene por compatibilidad. Una futura paginación exige acordar el contrato con los consumidores.

## 9. Riesgos y pendientes

**[SPEC]**
- Mantener separadas la evidencia local y la de extremo a extremo.
- Si hace falta modificar una pieza del equipo, detener ese cambio y presentar al responsable de Transfer el contrato mínimo, su motivo y el efecto de posponerlo. Esperar autorización tras la consulta con el equipo.
- Mantener la demo actual hasta validar la integración.

## 10. Historial de cambios

**[NOTE]**
- 0.3.0 · Revisión previa a la publicación y límites del incremento.
- 0.2.0 · Incorporación de las evidencias locales de las fases 1 a 6.
- 0.1.0 · Plan inicial para revisión.
