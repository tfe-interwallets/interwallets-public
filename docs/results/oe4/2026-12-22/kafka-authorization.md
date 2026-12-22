# T-12 · Autorización y registro de publicaciones en Kafka
**Version 1.0.0** · InterWallets · 22/12/2026

## AI READING INSTRUCTION

Leé [SPEC] para los controles y resultados. [NOTE] delimita lo que se puede afirmar sobre RNF-46 y E4.

## 1. Resultado

**[SPEC]**
El [broker privado](../../../../deploy/compose.transfer-kafka.yml) de Kafka 4.0.0 rechazó las nueve publicaciones sin permiso y permitió las tres autorizadas. La comprobación usó la configuración del perfil integrado, TLS con autenticación SASL, red interna y credenciales sintéticas. Rama local codex/oe4-verification sobre 3262d23 con cambios locales. Ver la [salida saneada](kafka-authorization.txt).

| Identidad autenticada | transfer.events | audit.events | gateway.access |
|---|---|---|---|
| transfer | Admitida | Metadatos denegados | Metadatos denegados |
| consent | Metadatos denegados | Admitida | Metadatos denegados |
| gateway | Metadatos denegados | Metadatos denegados | Admitida |
| audit | Escritura denegada | Escritura denegada | Escritura denegada |

1. El [cliente de prueba](../../../../scripts/transfer/KafkaAuthorizationCheck.java) comprobó las siete particiones vacías al inicio. Cada envío sin permiso produjo TopicAuthorizationException para el canal esperado. Tras los nueve rechazos, los desplazamientos finales de todas las particiones seguían en cero.
2. La identidad audit tiene lectura y consulta de metadatos en los tres canales. Las tres solicitudes Produce llegaron a la decisión WRITE y fueron rechazadas. En los otros seis casos Kafka impidió la publicación antes, en DESCRIBE durante Metadata.
3. Cada identidad productora publicó después en su propio canal. El lector autorizado recuperó exactamente tres mensajes, uno por canal, sin duplicados ni mensajes imprevistos.
4. El [verificador](../../../../scripts/transfer/test-kafka-authorization.ps1) contrastó las nueve combinaciones con el archivo de autorización, incluidas hora, identidad, operación, canal y tipo de solicitud. Comprobó permisos 0600 y recuperó los mismos nueve registros después de reemplazar el contenedor manteniendo su volumen.

## 2. Corrección y pruebas complementarias

**[SPEC]**
La primera serie confirmó las denegaciones y las entregas permitidas con los permisos existentes. El archivo original quedaba en la capa de escritura del contenedor. Se cambió únicamente el destino de registro del autorizador y su política de rotación. La serie final repitió la matriz y verificó la conservación. La [guía de auditoría](../../../implementation/consent-access-audit.md) documenta ubicación y límites.

Se repitieron las 17 pruebas de Auditoría y 14 del Gateway, sin fallos, errores ni omisiones. [TransferAuditTests](../../../../apps/backend/audit-service/src/test/java/com/interwallets/audit/TransferAuditTests.java) verifica el descarte de una fuente declarada incorrecta, el aviso sin identificadores de la orden y la posterior aceptación del evento válido. [GenericAuditEventTests](../../../../apps/backend/audit-service/src/test/java/com/interwallets/audit/GenericAuditEventTests.java) comprueba el aviso de evento incompleto sin referencia de cuenta ni traza. Ambos casos comprueban la ausencia de filas inválidas. Se validaron los tres modos de Compose.

**[NOTE]**
La prueba de permisos aísla el broker y el lector en un proyecto nuevo. Usa mensajes de control, sin invocar los consumidores de negocio. Los desplazamientos acreditan que las publicaciones rechazadas nunca estuvieron disponibles para consumo. La validación del contenido se ejercitó por separado. La [regresión integrada previa](privacy-recheck.md) acredita la ruta funcional de las operaciones, consentimientos y rechazos del gateway.

## 3. Reproducción y alcance

**[SPEC]**
Desde la raíz, con Docker Compose compatible con configs.content, JDK 25 y PowerShell 7, ejecutar las comprobaciones siguientes. El script usa certificados temporales y el cliente de la propia imagen de Kafka. Elimina únicamente su proyecto de prueba al finalizar.

```powershell
pwsh -NoProfile -File scripts/transfer/test-kafka-authorization.ps1
pwsh -NoProfile -File scripts/transfer/test-compose.ps1
./gradlew.bat :backend:audit-service:test --rerun :backend:api-gateway:test --rerun --no-parallel --max-workers=1 --continue --console=plain
```

**[NOTE]**
El resultado se limita al broker privado con las cuatro identidades de aplicación. El administrador conserva privilegios. No se simuló la pérdida del volumen, una rotación por tamaño o la alteración por personal administrador. No se evaluaron el broker general ni producción. La [matriz de OE4](security-review.md) reúne las evidencias de T-01, T-05, T-12 y T-19 para E4. Queda incorporar los resultados al TFM y completar E3 sobre la revisión de entrega.

## 4. Historial de cambios

**[NOTE]**
- 1.0.0 · Matriz de permisos, rechazo sin persistencia y conservación de las decisiones de Kafka.
