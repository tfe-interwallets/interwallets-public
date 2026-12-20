# Ficha de ejecución y aceptación de OE6
**Version 1.0.0** · InterWallets · 2026-12-20 · Plantilla sin resultados

---

## AI READING INSTRUCTION

Leé [SPEC] y [BUG] para completar la ficha. Usá [NOTE] como contexto. Los bloques [?] indican información pendiente.

---

## 1. Identificación de la serie

**[SPEC]**
Copiar esta ficha como `run-record.md` en una carpeta nueva de `docs/results/oe6/`. Aplicar el [protocolo de resiliencia](oe6-resilience-protocol.md) y la [guía del ejecutor](../../scripts/resilience/README.md). Conservar la versión cerrada antes de la fase final.

**[?]**
| Dato | Registro |
| --- | --- |
| Identificador, responsable y fecha UTC | Pendiente |
| Versión del protocolo, rama y SHA completo construido | Pendiente |
| Árbol limpio, imágenes por servicio e identificadores | Pendiente |
| Equipo, CPU, RAM, límites y red | Pendiente |
| SO, Docker, Compose, Java y Python | Pendiente |
| Gateway, tiempos, antigüedad y perfiles efectivos | Pendiente |
| Usuario sintético, permisos y semilla contrastada, sin secretos | Pendiente |
| Archivos de contraste, trazas, CB y métricas de recursos | Pendiente |
| Diferencias respecto a la referencia y riesgos para la comparación | Pendiente |

## 2. Cierre del piloto

**[SPEC]**
Registrar los cuatro P95 de E1 con la precisión disponible antes de redondear H. Verificar las 28 celdas y resolver las alarmas antes de autorizar la serie final.

**[?]**
| Perfil | n sano esperado | n observado | P95 E1 en ms | Evidencia |
| --- | ---: | ---: | ---: | --- |
| baseline | 10 | — | — | — |
| retry | 10 | — | — | — |
| cb | 10 | — | — | — |
| full | 10 | — | — | — |

| Parámetro | Regla del protocolo | Valor fijado |
| --- | --- | --- |
| H | Techo del mayor P95 de E1 | — ms |
| L | Mínimo de 5.000 y 3.500 + H | — ms |
| R para baseline y retry | L / 1.000 | — s |
| R para cb y full | 30 + L / 1.000 | — s |

- Celdas válidas / previstas, alarmas, incidencias y evidencia de revisión: pendiente.
- Configuración ratificada o cambios que obligan a repetir el piloto: pendiente.
- Decisión: pendiente. Elegir «iniciar serie final», «repetir piloto» o «detener y documentar».
- Responsable, motivo, fecha UTC y referencia a la ficha cerrada: pendiente.

## 3. Registro de la fase final

**[SPEC]**
Guardar la tabla completa por escenario, perfil, repetición y fase en un anexo. Usar la misma clave para las evidencias y las diferencias respecto de la referencia. Conservar los intentos invalidados y su motivo.

```text
serie,sha,escenario,perfil,repeticion,fase,inicio_utc,fin_utc,n,completas,parciales,fallidas,incorrectas,sim_a_correctas,p50_ms,p95_ms,llamadas_b_media,adicionales_b_media,max_por_endpoint,estado_cb,recuperacion_s,resultado_recuperacion,validez,incidencia,evidencia
```

**[?]**
| Control | Observado | Evidencia o incidencia |
| --- | --- | --- |
| Celdas ordinarias / 72 y consultas / 2.160 | — | — |
| Celdas E6 / 20 y consultas durante la caída / 200 | — | — |
| Sondeos reales, recuperaciones a tiempo, tardías y no observadas | — | — |
| Intentos invalidados, repeticiones y celdas pendientes | — | — |
| Comparaciones con baseline por escenario y perfil | — | — |

## 4. Dictamen para el apartado 4.3.3

**[SPEC]**
Repetir una fila por requisito, escenario y perfil. Distinguir un incumplimiento observado de una falta de evidencia y documentar los límites de extrapolación.

**[?]**
| Requisito | Escenario y perfil | Criterio fijado | Resultado y n | Dictamen | Evidencia y limitación |
| --- | --- | --- | --- | --- | --- |
| Pendiente | — | — | — | Sin verificar | — |

- Beneficio observado y coste en latencia o llamadas: pendiente.
- Resultados inesperados y alcance de las conclusiones: pendiente.
- Casos complementarios de interfaz, trazabilidad, gateway y eventos: pendiente.

## 5. Historial

**[NOTE]**
- 1.0.0 · Plantilla para identificar la serie y separar el cierre del piloto de los resultados finales.
