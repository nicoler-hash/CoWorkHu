#!/usr/bin/env bash
# Escenario 13: dos solicitudes simultáneas para la misma sala y horario (una 201 y la otra 409).
# Requisitos: backend en marcha con el perfil demo (reloj fijo) y curl instalado.
BASE="${BASE_URL:-http://localhost:8080}"
TOKEN=$(curl -s -X POST "$BASE/auth/login" -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"admin123"}' | sed -E 's/.*"token":"([^"]+)".*/\1/')

book() {
  curl -s -o "/tmp/booking-$1.json" -w "Solicitud $1 -> HTTP %{http_code}\n" -X POST "$BASE/api/reservas" \
    -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
    -d "{\"memberId\":$2,\"roomId\":5,\"startTime\":\"2030-06-25T10:00:00\",\"endTime\":\"2030-06-25T11:00:00\",\"attendees\":4}"
}
book A 3 &
book B 4 &
wait
echo "--- cuerpos ---"; cat /tmp/booking-A.json; echo; cat /tmp/booking-B.json; echo
