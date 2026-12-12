# Troubleshooting del despliegue local: login con Keycloak

Problema típico: al hacer clic en login en la web, NextAuth muestra un "Server error" y el navegador no puede abrir la página de Keycloak.

## Causa

El entorno local levanta Keycloak con el hostname interno de Docker:

- `docker-compose.yml` (línea 46): `KC_HOSTNAME=http://keycloak:8180`
- `.env.local.example` del web: `AUTH_KEYCLOAK_ISSUER=http://keycloak:8180/realms/interwallets`

Al iniciar sesión, el navegador es redirigido a `http://keycloak:8180/...`. Para que eso funcione, el sistema operativo tiene que resolver `keycloak` a `127.0.0.1`. Si no hay una entrada en el archivo `hosts`, el nombre no resuelve y el login falla.

## Solución

1. Abrir PowerShell como **Administrador** y ejecutar:

   ```powershell
   Add-Content -Path C:\Windows\System32\drivers\etc\hosts -Value "`n127.0.0.1 keycloak"
   ipconfig /flushdns
   ```

2. Cerrar y volver a abrir el navegador (o probar en una ventana de incógnito).
3. Volver a entrar al login.

### Verificación

- `ping keycloak` responde desde `127.0.0.1`.
- En el navegador, `http://keycloak:8180` abre Keycloak.

## Si sigue fallando

Revisar que el `.env.local` del web tenga exactamente:

```env
AUTH_KEYCLOAK_ISSUER=http://keycloak:8180/realms/interwallets
```

No usar `localhost`: el token emitido trae `keycloak:8180` como issuer, y no coincidiría con `localhost:8180`.

Nota: en un caso revisado, el `.env.local` tenía `localhost:8180`, distinto del `.example`. Si localmente funciona, no hace falta tocarlo, pero para reproducir el entorno de otra persona conviene copiar el `.example` tal cual.

## Limpieza del archivo hosts

Si el comando de arriba se ejecutó varias veces, la línea `127.0.0.1 keycloak` puede quedar repetida (en un caso revisado aparecía 9 veces). No rompe nada, pero se puede dejar una sola editando el archivo hosts como administrador.
