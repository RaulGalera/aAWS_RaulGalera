#!/usr/bin/env bash
# ============================================================================
#  aJWT · Comprobaciones propias de la VARIANTE 3 (Raul Galera Canet)
#    1. Duración del token: exp - iat = BIBLIOTECA_JWT_MINUTOS * 60 (60 min por defecto)
#    2. Política de contraseñas: >= 8 caracteres y sin la parte del email anterior a la @
#    3. Informe GET /api/libros/{id}/historial: solo BIBLIOTECARIO (401 sin token, 403 socio)
#  Uso:   BIB_EMAIL=... BIB_PASSWORD=... bash probar_variante.sh http://127.0.0.1:8080 [minutos]
# ============================================================================
set -u
BASE="${1:-http://127.0.0.1:8080}"
MINUTOS="${2:-60}"
BIB_EMAIL="${BIB_EMAIL:?Define BIB_EMAIL}"; BIB_PASSWORD="${BIB_PASSWORD:?Define BIB_PASSWORD}"
SUF=$(date +%s); CUERPO=$(mktemp); trap 'rm -f "$CUERPO"' EXIT
OK=0; FALLO=0

peticion() {  # peticion METODO RUTA [TOKEN] [JSON]
  local args=(-s -o "$CUERPO" -w '%{http_code}' -X "$1" "$BASE$2")
  [ -n "${3:-}" ] && args+=(-H "Authorization: Bearer $3")
  [ -n "${4:-}" ] && args+=(-H "Content-Type: application/json" --data "$4")
  COD=$(curl "${args[@]}")
}
comprobar() {
  if [ "$COD" = "$2" ]; then OK=$((OK+1)); printf '  OK    %-64s %s\n' "$1" "$COD"
  else FALLO=$((FALLO+1)); printf '  FALLO %-64s esperado %s, obtenido %s\n' "$1" "$2" "$COD"; head -c 300 "$CUERPO"; echo; fi
}
carga() {  # decodifica la parte central (payload) de un JWT
  local p; p=$(echo "$1" | cut -d. -f2 | tr '_-' '/+')
  while [ $(( ${#p} % 4 )) -ne 0 ]; do p="$p="; done
  echo "$p" | base64 -d 2>/dev/null
}

peticion POST /api/auth/login "" "{\"email\":\"$BIB_EMAIL\",\"password\":\"$BIB_PASSWORD\"}"
TB=$(jq -r '.token' "$CUERPO")

echo "== [V3-1] Duración del token: $MINUTOS min =="
DUR=$(carga "$TB" | jq '.exp - .iat'); COD=$DUR; comprobar "exp - iat del token (segundos)" $((MINUTOS*60))
COD=$(jq -r '.expiraEnSegundos' "$CUERPO"); comprobar "expiraEnSegundos en la respuesta del login" $((MINUTOS*60))

echo "== [V3-2] Política de contraseñas =="
EMAIL="variante.$SUF@prueba.local"
peticion POST /api/socios "$TB" "{\"nombre\":\"Socio variante\",\"email\":\"$EMAIL\"}"; SOCIO=$(jq -r '.id' "$CUERPO")
peticion POST /api/auth/registro "" "{\"email\":\"$EMAIL\",\"password\":\"Abc-12\"}"
comprobar "7 caracteres o menos -> 400" 400
peticion POST /api/auth/registro "" "{\"email\":\"$EMAIL\",\"password\":\"X-VARIANTE.$SUF-2026\"}"
comprobar "contiene la parte local del email (mayúsculas) -> 400" 400
peticion POST /api/auth/registro "" "{\"email\":\"$EMAIL\",\"password\":\"Clave-buena-1\"}"
comprobar "8+ caracteres y sin la parte local -> 201" 201
peticion POST /api/auth/login "" "{\"email\":\"$EMAIL\",\"password\":\"Clave-buena-1\"}"; TS=$(jq -r '.token' "$CUERPO")

echo "== [V3-3] Informe /api/libros/{id}/historial solo BIBLIOTECARIO =="
peticion GET /api/libros/1/historial;        comprobar "historial sin token -> 401" 401
peticion GET /api/libros/1/historial "$TS";  comprobar "historial como SOCIO -> 403" 403
peticion GET /api/libros/1/historial "$TB";  comprobar "historial como BIBLIOTECARIO -> 200" 200
peticion GET /api/libros/1;                  comprobar "pero GET /api/libros/1 sigue siendo público -> 200" 200

peticion DELETE "/api/socios/$SOCIO" "$TB"   # limpieza (su cuenta se borra en cascada)
echo; echo "Resultado: $OK correctas, $FALLO fallidas"
[ "$FALLO" -eq 0 ]
