#!/usr/bin/env bash
# ============================================================================
#  aJWT · Preparación de la instancia (se ejecuta UNA vez, en la instancia, con sudo)
#    sudo bash ~/preparar_ajwt.sh
#  - Crea la tabla usuario (sql/05_usuarios_api.sql) si no existe.
#  - Genera EN LA INSTANCIA el secreto JWT (openssl rand -base64 48) y la contraseña
#    inicial del bibliotecario, y los añade a /etc/biblioteca/biblioteca.env (chmod 600).
#    Nada de eso sale de la instancia ni pasa por el repositorio.
#  - Instala jq para las baterías de pruebas.
# ============================================================================
set -euo pipefail
ENV=/etc/biblioteca/biblioteca.env
SQL="${1:-$HOME/05_usuarios_api.sql}"

command -v jq >/dev/null || apt-get install -y -qq jq

if mysql -N -e "SELECT 1 FROM information_schema.tables WHERE table_schema='biblioteca' AND table_name='usuario'" | grep -q 1; then
  echo "La tabla usuario ya existe"
else
  mysql biblioteca < "$SQL" && echo "Tabla usuario creada"
fi

anadir() {  # anadir VARIABLE VALOR  (solo si la variable aún no está en el .env)
  grep -q "^$1=" "$ENV" || { echo "$1=$2" >> "$ENV"; echo "Añadida $1"; }
}
anadir BIBLIOTECA_JWT_SECRETO "$(openssl rand -base64 48 | tr -d '\n')"
anadir BIBLIOTECA_JWT_MINUTOS 60
anadir BIBLIOTECA_BIBLIOTECARIO_EMAIL bibliotecario@biblioteca.local
anadir BIBLIOTECA_BIBLIOTECARIO_PASSWORD "$(openssl rand -base64 18 | tr -d '/+=\n')"
chown root:root "$ENV"; chmod 600 "$ENV"
echo "Listo. Variables en $ENV (solo root). Para las pruebas:"
echo "  export BIB_EMAIL=\$(sudo grep -oP '^BIBLIOTECA_BIBLIOTECARIO_EMAIL=\\K.*' $ENV)"
echo "  export BIB_PASSWORD=\$(sudo grep -oP '^BIBLIOTECA_BIBLIOTECARIO_PASSWORD=\\K.*' $ENV)"
echo "  bash ~/probar_seguridad.sh http://127.0.0.1:8080"
