#!/usr/bin/env bash
# ============================================================================
#  aJWT · Batería de comprobaciones de seguridad de la API de la biblioteca
#  Uso:   BIB_EMAIL=... BIB_PASSWORD=... bash probar_seguridad.sh http://127.0.0.1:8080
#  Necesita curl y jq (en la instancia: sudo apt install -y jq).
#  Crea sus propios datos (un autor, un libro y dos socios con sufijo único),
#  así que funciona con cualquier variante y se puede repetir.
#  Si tus records usan otros nombres de campo, ajusta los JSON de la sección DATOS.
# ============================================================================
set -u
BASE="${1:-http://127.0.0.1:8080}"
BIB_EMAIL="${BIB_EMAIL:?Define BIB_EMAIL con el email del bibliotecario}"
BIB_PASSWORD="${BIB_PASSWORD:?Define BIB_PASSWORD con su contraseña}"
PASS_SOCIO="${PASS_SOCIO:-Prueba-segura-2026}"    # cumple las cuatro políticas de variante

SUF=$(date +%s)
CUERPO=$(mktemp); CABECERAS=$(mktemp)
trap 'rm -f "$CUERPO" "$CABECERAS"' EXIT
OK=0; FALLO=0

# peticion METODO RUTA [TOKEN] [JSON]  -> deja el código en $COD, el cuerpo en $CUERPO
peticion() {
  local metodo="$1" ruta="$2" token="${3:-}" datos="${4:-}"
  local args=(-s -o "$CUERPO" -D "$CABECERAS" -w '%{http_code}' -X "$metodo" "$BASE$ruta")
  [ -n "$token" ] && args+=(-H "Authorization: Bearer $token")
  [ -n "$datos" ] && args+=(-H "Content-Type: application/json" --data "$datos")
  COD=$(curl "${args[@]}")
}

comprobar() {   # comprobar "descripción" esperado
  if [ "$COD" = "$2" ]; then
    OK=$((OK+1)); printf '  OK    %-62s %s\n' "$1" "$COD"
  else
    FALLO=$((FALLO+1)); printf '  FALLO %-62s esperado %s, obtenido %s\n' "$1" "$2" "$COD"
    head -c 300 "$CUERPO"; echo
  fi
}

comprobar_campo() {  # comprobar_campo "descripción" filtro_jq valor_esperado
  local real; real=$(jq -r "$2" "$CUERPO" 2>/dev/null)
  if [ "$real" = "$3" ]; then OK=$((OK+1)); printf '  OK    %-62s %s\n' "$1" "$real"
  else FALLO=$((FALLO+1)); printf '  FALLO %-62s esperado %s, obtenido %s\n' "$1" "$3" "$real"; fi
}

login() {  # login EMAIL PASSWORD -> deja el token en $TOKEN (sin subshell, para conservar $COD)
  peticion POST /api/auth/login "" "{\"email\":\"$1\",\"password\":\"$2\"}"
  TOKEN=$(jq -r '.token // empty' "$CUERPO")
}

echo "== Acceso público y sin token =="
peticion GET /api/estado;                     comprobar "GET /api/estado sin token" 200
peticion GET /api/libros;                     comprobar "GET /api/libros sin token" 200
peticion POST /api/autores "" '{"nombre":"X"}'; comprobar "POST /api/autores sin token" 401
comprobar_campo "  el 401 usa el formato común (campo estado)" '.estado' 401
if grep -qi '^X-Alumno:' "$CABECERAS"; then OK=$((OK+1)); echo "  OK    el 401 lleva la cabecera X-Alumno"
else FALLO=$((FALLO+1)); echo "  FALLO el 401 NO lleva la cabecera X-Alumno (¿orden del filtro?)"; fi
peticion GET /api/socios;                     comprobar "GET /api/socios sin token" 401

echo "== Login del bibliotecario y datos de prueba =="
login "$BIB_EMAIL" "$BIB_PASSWORD"; TB=$TOKEN;    comprobar "login del bibliotecario" 200
[ -z "$TB" ] && { echo "Sin token de bibliotecario: no se puede seguir."; exit 1; }

# ----- DATOS (ajusta los nombres de campo si tus records son distintos) -----
EMAIL_A="socia.a.$SUF@prueba.local"; EMAIL_B="socio.b.$SUF@prueba.local"
ISBN="978$(printf '%010d' $((SUF % 10000000000)))"
peticion POST /api/autores "$TB" '{"nombre":"Autora de prueba aJWT","nacionalidad":"Española","anioNacimiento":1970}'
comprobar "POST /api/autores como BIBLIOTECARIO" 201; AUTOR=$(jq -r '.id' "$CUERPO")
peticion POST /api/libros "$TB" "{\"isbn\":\"$ISBN\",\"titulo\":\"Libro de prueba aJWT\",\"anioPublicacion\":2020,\"genero\":\"Prueba\",\"ejemplares\":3,\"autorId\":$AUTOR}"
comprobar "POST /api/libros como BIBLIOTECARIO" 201; LIBRO=$(jq -r '.id' "$CUERPO")
peticion POST /api/socios "$TB" "{\"nombre\":\"Socia A de prueba\",\"email\":\"$EMAIL_A\"}"
comprobar "POST /api/socios (A) como BIBLIOTECARIO" 201; SOCIO_A=$(jq -r '.id' "$CUERPO")
peticion POST /api/socios "$TB" "{\"nombre\":\"Socio B de prueba\",\"email\":\"$EMAIL_B\"}"
comprobar "POST /api/socios (B) como BIBLIOTECARIO" 201; SOCIO_B=$(jq -r '.id' "$CUERPO")

echo "== Registro =="
peticion POST /api/auth/registro "" "{\"email\":\"$EMAIL_A\",\"password\":\"$PASS_SOCIO\"}"
comprobar "registro de la socia A" 201
comprobar_campo "  la respuesta no incluye el hash" 'has("passwordHash")' false
comprobar_campo "  el rol asignado es SOCIO" '.rol' SOCIO
peticion POST /api/auth/registro "" "{\"email\":\"$EMAIL_A\",\"password\":\"$PASS_SOCIO\"}"
comprobar "registro repetido" 409
peticion POST /api/auth/registro "" "{\"email\":\"nadie.$SUF@prueba.local\",\"password\":\"$PASS_SOCIO\"}"
comprobar "registro con un email que no es de ningún socio" 400
peticion POST /api/auth/registro "" "{\"email\":\"$EMAIL_B\",\"password\":\"abc\"}"
comprobar "registro con contraseña que incumple la política" 400
peticion POST /api/auth/registro "" "{\"email\":\"$EMAIL_B\",\"password\":\"$PASS_SOCIO\",\"rol\":\"BIBLIOTECARIO\"}"
if [ "$COD" = 201 ]; then
  comprobar "registro de B intentando elegir rol (se ignora)" 201
  comprobar_campo "  B sigue siendo SOCIO" '.rol' SOCIO
else
  comprobar "registro de B intentando elegir rol (se rechaza)" 400
  peticion POST /api/auth/registro "" "{\"email\":\"$EMAIL_B\",\"password\":\"$PASS_SOCIO\"}"
  comprobar "registro del socio B" 201
fi

echo "== Login =="
peticion POST /api/auth/login "" "{\"email\":\"$EMAIL_A\",\"password\":\"incorrecta-123\"}"
comprobar "login con contraseña incorrecta" 401; MSG1=$(jq -r '.mensaje' "$CUERPO")
peticion POST /api/auth/login "" "{\"email\":\"nadie.$SUF@prueba.local\",\"password\":\"incorrecta-123\"}"
comprobar "login con email inexistente" 401;    MSG2=$(jq -r '.mensaje' "$CUERPO")
if [ "$MSG1" = "$MSG2" ]; then OK=$((OK+1)); echo "  OK    mismo mensaje en ambos casos (sin enumeración)"
else FALLO=$((FALLO+1)); echo "  FALLO los mensajes difieren: '$MSG1' / '$MSG2'"; fi
login "$EMAIL_A" "$PASS_SOCIO"; TA=$TOKEN;        comprobar "login de la socia A" 200
login "$EMAIL_B" "$PASS_SOCIO"; TBS=$TOKEN;       comprobar "login del socio B" 200
peticion GET /api/auth/yo "$TA";              comprobar "GET /api/auth/yo (A)" 200
comprobar_campo "  socioId del token = id de la socia A" '.socioId' "$SOCIO_A"

echo "== Autorización por función (rol) =="
peticion POST /api/autores "$TA" '{"nombre":"X"}';  comprobar "POST /api/autores como SOCIO" 403
comprobar_campo "  el 403 usa el formato común (campo estado)" '.estado' 403
peticion GET /api/socios "$TA";               comprobar "GET /api/socios (lista) como SOCIO" 403
peticion GET /api/prestamos "$TA";            comprobar "GET /api/prestamos (lista) como SOCIO" 403
peticion GET /api/socios "$TB";               comprobar "GET /api/socios como BIBLIOTECARIO" 200

echo "== Autorización por objeto (propiedad) =="
peticion GET "/api/socios/$SOCIO_A" "$TA";    comprobar "A consulta su propia ficha" 200
peticion GET "/api/socios/$SOCIO_B" "$TA";    comprobar "A consulta la ficha de B" 403
peticion GET "/api/socios/$SOCIO_B/prestamos" "$TA"; comprobar "A consulta los préstamos de B" 403
peticion POST /api/prestamos "$TA" "{\"libroId\":$LIBRO,\"socioId\":$SOCIO_B}"
comprobar "A crea un préstamo a nombre de B" 403
peticion POST /api/prestamos "$TA" "{\"libroId\":$LIBRO,\"socioId\":$SOCIO_A}"
comprobar "A crea un préstamo a su nombre" 201;  PRESTAMO=$(jq -r '.id' "$CUERPO")
peticion GET "/api/prestamos/$PRESTAMO" "$TA";  comprobar "A consulta su préstamo" 200
peticion GET "/api/prestamos/$PRESTAMO" "$TBS"; comprobar "B consulta el préstamo de A" 403
peticion PUT "/api/prestamos/$PRESTAMO/devolucion" "$TA"; comprobar "A registra la devolución" 403
peticion PUT "/api/prestamos/$PRESTAMO/devolucion" "$TB"; comprobar "el BIBLIOTECARIO registra la devolución" 200

echo "== Tokens no válidos =="
# Se cambia el PRIMER carácter de la firma (el último solo lleva bits de relleno)
CAB=${TA%%.*}; RESTO=${TA#*.}; CARGA=${RESTO%%.*}; FIRMA=${RESTO#*.}
NUEVO=$( [ "${FIRMA:0:1}" = "A" ] && echo B || echo A )
MANIPULADO="$CAB.$CARGA.$NUEVO${FIRMA:1}"
peticion GET /api/auth/yo "$MANIPULADO";      comprobar "token con la firma alterada" 401
peticion GET /api/auth/yo "esto.no.es-un-token"; comprobar "token mal formado" 401
COD=$(curl -s -o "$CUERPO" -w '%{http_code}' -H "Authorization: $TA" "$BASE/api/auth/yo")
comprobar "cabecera Authorization sin 'Bearer '" 401

echo
echo "Resultado: $OK correctas, $FALLO fallidas"
[ "$FALLO" -eq 0 ]
