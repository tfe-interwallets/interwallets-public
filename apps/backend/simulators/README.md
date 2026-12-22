# Simuladores de proveedores
**Version 1.0.0** · InterWallets · 22/12/2026

## 1. Alcance

**[SPEC]**
El módulo Gradle `:backend:simulators` agrupa los proveedores sintéticos [Sim-A](sim-a/), [Sim-B](sim-b/) y [Sim-C](sim-c/) y el código compartido de [transferencias](transfer-support/). Consultá la [guía del backend](../README.md) para iniciar cada servicio desde la raíz.

## 2. Verificación de OE4

**[NOTE]**
Para repetir la verificación de los canales internos, consultá la [configuración TLS](../../../docs/implementation/internal-tls.md) y los [resultados de RNF-04](../../../docs/results/oe4/2026-12-22/README.md). Usá datos sintéticos y conservá por separado cada serie de resultados.

Este archivo da al módulo agrupador un archivo propio en el mapa de Nx. Los archivos de cada submódulo se asignan a sus respectivos proyectos.

## 3. Historial

**[NOTE]**
- 1.0.0 · Referencias de desarrollo y verificación de los simuladores.
