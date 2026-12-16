#!/usr/bin/bash

# Generador de datos de prueba para el proyecto

set -euo pipefail

BASE="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
SALIDA="$BASE/test_csv"
SEMILLA=42

while (($# > 0)); do
  case "$1" in
  --salida)
    SALIDA="${2:?Falta la carpeta de salida}"
    shift 2
    ;;
  --semilla)
    SEMILLA="${2:?Falta la semilla}"
    shift 2
    ;;
  -h | --help)
    echo "Uso: bash generador.sh [--salida carpeta] [--semilla entero]"
    exit 0
    ;;
  *)
    echo "Opción desconocida: $1" >&2
    exit 1
    ;;
  esac
done

if [[ ! "$SEMILLA" =~ ^[0-9]+$ ]]; then
  echo "La semilla debe ser un entero no negativo." >&2
  exit 1
fi

mkdir -p -- "$SALIDA"
SALIDA="$(cd -- "$SALIDA" && pwd)"

cat >"$SALIDA/Aeropuertos.csv" <<'CSV'
AeropuertoID,Nombre,Ciudad,Pais,ZonaHoraria
XPL,Aeropuerto Internacional de Palmerola,Comayagua,Honduras,America/Tegucigalpa
TGU,Aeropuerto Internacional Toncontín,Tegucigalpa,Honduras,America/Tegucigalpa
SAP,Aeropuerto Internacional Ramón Villeda Morales,San Pedro Sula,Honduras,America/Tegucigalpa
RTB,Aeropuerto Internacional Juan Manuel Gálvez,Roatán,Honduras,America/Tegucigalpa
LCE,Aeropuerto Internacional Golosón,La Ceiba,Honduras,America/Tegucigalpa
LHR,Aeropuerto de Heathrow,Londres,Reino Unido,Europe/London
LGW,Aeropuerto de Gatwick,Londres,Reino Unido,Europe/London
STN,Aeropuerto de Stansted,Londres,Reino Unido,Europe/London
LTN,Aeropuerto de Luton,Londres,Reino Unido,Europe/London
LCY,Aeropuerto de la Ciudad de Londres,Londres,Reino Unido,Europe/London
MEX,Aeropuerto Internacional de la Ciudad de México,Ciudad de México,México,America/Mexico_City
CUN,Aeropuerto Internacional de Cancún,Cancún,México,America/Cancun
GDL,Aeropuerto Internacional de Guadalajara,Guadalajara,México,America/Mexico_City
MTY,Aeropuerto Internacional de Monterrey,Monterrey,México,America/Monterrey
TIJ,Aeropuerto Internacional de Tijuana,Tijuana,México,America/Tijuana
SJD,Aeropuerto Internacional de Los Cabos,San José del Cabo,México,America/Mazatlan
PVR,Aeropuerto Internacional de Puerto Vallarta,Puerto Vallarta,México,America/Mexico_City
MID,Aeropuerto Internacional de Mérida,Mérida,México,America/Merida
BJX,Aeropuerto Internacional del Bajío,León,México,America/Mexico_City
CUL,Aeropuerto Internacional de Culiacán,Culiacán,México,America/Mazatlan
ATL,Aeropuerto Internacional Hartsfield-Jackson de Atlanta,Atlanta,Estados Unidos,America/New_York
LAX,Aeropuerto Internacional de Los Ángeles,Los Ángeles,Estados Unidos,America/Los_Angeles
ORD,Aeropuerto Internacional O’Hare de Chicago,Chicago,Estados Unidos,America/Chicago
DFW,Aeropuerto Internacional de Dallas-Fort Worth,Dallas,Estados Unidos,America/Chicago
DEN,Aeropuerto Internacional de Denver,Denver,Estados Unidos,America/Denver
JFK,Aeropuerto Internacional John F. Kennedy,Nueva York,Estados Unidos,America/New_York
SFO,Aeropuerto Internacional de San Francisco,San Francisco,Estados Unidos,America/Los_Angeles
SEA,Aeropuerto Internacional de Seattle-Tacoma,Seattle,Estados Unidos,America/Los_Angeles
LAS,Aeropuerto Internacional Harry Reid,Las Vegas,Estados Unidos,America/Los_Angeles
MCO,Aeropuerto Internacional de Orlando,Orlando,Estados Unidos,America/New_York
MIA,Aeropuerto Internacional de Miami,Miami,Estados Unidos,America/New_York
CLT,Aeropuerto Internacional Charlotte Douglas,Charlotte,Estados Unidos,America/New_York
PHX,Aeropuerto Internacional Phoenix Sky Harbor,Phoenix,Estados Unidos,America/Phoenix
IAH,Aeropuerto Intercontinental George Bush,Houston,Estados Unidos,America/Chicago
BOS,Aeropuerto Internacional Logan,Boston,Estados Unidos,America/New_York
MSP,Aeropuerto Internacional de Minneapolis-Saint Paul,Minneapolis,Estados Unidos,America/Chicago
DTW,Aeropuerto Metropolitano de Detroit,Detroit,Estados Unidos,America/Detroit
PHL,Aeropuerto Internacional de Filadelfia,Filadelfia,Estados Unidos,America/New_York
BWI,Aeropuerto Internacional de Baltimore-Washington,Baltimore,Estados Unidos,America/New_York
SLC,Aeropuerto Internacional de Salt Lake City,Salt Lake City,Estados Unidos,America/Denver
SAN,Aeropuerto Internacional de San Diego,San Diego,Estados Unidos,America/Los_Angeles
TPA,Aeropuerto Internacional de Tampa,Tampa,Estados Unidos,America/New_York
IAD,Aeropuerto Internacional Washington-Dulles,Washington,Estados Unidos,America/New_York
DCA,Aeropuerto Nacional Ronald Reagan de Washington,Washington,Estados Unidos,America/New_York
HNL,Aeropuerto Internacional Daniel K. Inouye,Honolulu,Estados Unidos,Pacific/Honolulu
AUS,Aeropuerto Internacional Austin-Bergstrom,Austin,Estados Unidos,America/Chicago
MSY,Aeropuerto Internacional Louis Armstrong de Nueva Orleans,Nueva Orleans,Estados Unidos,America/Chicago
PDX,Aeropuerto Internacional de Portland,Portland,Estados Unidos,America/Los_Angeles
SJC,Aeropuerto Internacional Norman Y. Mineta de San José,San José,Estados Unidos,America/Los_Angeles
SMF,Aeropuerto Internacional de Sacramento,Sacramento,Estados Unidos,America/Los_Angeles
CSV

LC_ALL=C awk -F, -v salida="$SALIDA" -v semilla="$SEMILLA" '
# Generador pseudoaleatorio reproducible (Park-Miller).
function azar(maximo) {
    estado = (estado * 16807) % 2147483647
    return int(estado % maximo) + 1
}

BEGIN {
    OFS = ","
    estado = semilla % 2147483646 + 1
    vuelos = salida "/Vuelos.csv"
    pasajeros = salida "/Pasajeros.csv"
    reservas = salida "/Reservas.csv"
    grande = salida "/Reservas_100000.csv"

    split("Miguel|Camila|Raúl|Adriana|Luis|Valeria|Manuel|Teresa|Ana|Carlos|Sofía|Diego|Elena|David|Lucía", nombres, "|")
    split("Morales|Rivera|Guardado|Suárez|Campos|Pérez|López|Mendoza|Ortiz|Vargas|Espinoza|Rodríguez|Molina", apellidos, "|")
    split("Hondureña|Mexicana|Guatemalteca|Salvadoreña|Nicaragüense|Costarricense|Colombiana|Estadounidense", nacionalidades, "|")
    split("Programado|Abordando|En vuelo|Aterrizado|Cancelado", estadosVuelo, "|")
    split("Confirmada|Abordada|Cancelada", estadosReserva, "|")
    split("100|120|150|180|220", capacidades, "|")
    split("A|B|C|D|E|F", letras, "|")
    observaciones[1] = "Sin observaciones."
    observaciones[2] = "Equipaje de mano únicamente."
    observaciones[3] = "Prefiere asiento junto a la ventana."
    observaciones[4] = "Solicita asistencia para el embarque y confirmación de su equipaje de mano."
    observaciones[5] = "Viaja con una persona menor de edad; procurar asientos cercanos si es posible."
    observaciones[6] = "Requiere apoyo para ubicar la puerta de embarque y llegar con tiempo suficiente. Solicita recibir información sobre cambios de horario por correo electrónico."
    observaciones[7] = "El pasajero solicita asistencia al llegar al aeropuerto y durante el proceso de embarque. Se debe confirmar el horario de presentación y la disponibilidad de espacio para equipaje. En caso de cambios en el itinerario se solicita notificar con anticipación por correo."
}

# Leer solamente los códigos de aeropuertos para las llaves foráneas.
NR > 1 { codigos[++cantidad] = $1 }

END {
    # Vuelos: 1000 llaves únicas y aeropuertos válidos.
    print "VueloID,NumeroVuelo,OrigenID,DestinoID,FechaSalida,DuracionMin,Capacidad,EstadoVuelo,TarifaBase" > vuelos
    for (i = 1; i <= 1000; i++) {
        origen = azar(cantidad)
        destino = azar(cantidad - 1)
        if (destino >= origen) destino++
        mes[i] = azar(12)
        dia[i] = azar(28)
        fecha = sprintf("2026-%02d-%02d", mes[i], dia[i])
        tarifa[i] = (3999 + azar(86001)) / 100
        print i, sprintf("HN%06d", i), codigos[origen], codigos[destino], fecha, 59 + azar(541), capacidades[azar(5)], estadosVuelo[azar(5)], sprintf("%.2f", tarifa[i]) > vuelos
    }
    close(vuelos)

    # Pasajeros: documentos y correos únicos, fechas válidas.
    print "PasajeroID,NombreCompleto,Documento,Nacionalidad,FechaNacimiento,Correo,ViajeroFrecuente" > pasajeros
    for (i = 1; i <= 5000; i++) {
        nombre = nombres[azar(15)] " " apellidos[azar(13)] " " apellidos[azar(13)]
        fecha = sprintf("%04d-%02d-%02d", 1947 + azar(60), azar(12), azar(28))
        frecuente = (azar(2) == 1 ? "true" : "false")
        print i, nombre, sprintf("HN-%08d", i), nacionalidades[azar(8)], fecha, sprintf("pasajero%05d@ejemplo.hn", i), frecuente > pasajeros
    }
    close(pasajeros)

    # Reservas: 100 por vuelo en el archivo grande, 10 en el pequeño.
    # El asiento no se repite dentro del mismo vuelo.
    encabezado = "ReservaID,PasajeroID,VueloID,Asiento,Clase,EstadoReserva,FechaReserva,Precio,Observaciones"
    print encabezado > reservas
    print encabezado > grande
    for (i = 1; i <= 100000; i++) {
        vuelo = (i - 1) % 1000 + 1
        turno = int((i - 1) / 1000)
        pasajero = (vuelo * 37 + turno * 53) % 5000 + 1
        asiento = (int(turno / 6) + 1) letras[turno % 6 + 1]
        clase = (azar(2) == 1 ? "Económica" : "Ejecutiva")
        estadoReserva = estadosReserva[azar(3)]
        # Fecha de reserva en el mes anterior al vuelo.
        mesReserva = mes[vuelo] - 1
        anioReserva = 2026
        if (mesReserva == 0) { mesReserva = 12; anioReserva = 2025 }
        fecha = sprintf("%04d-%02d-%02d", anioReserva, mesReserva, azar(28))
        precio = tarifa[vuelo] * (clase == "Ejecutiva" ? 1.5 : 1)
        fila = i OFS pasajero OFS vuelo OFS asiento OFS clase OFS estadoReserva OFS fecha OFS sprintf("%.2f", precio) OFS observaciones[azar(7)]
        print fila > grande
        if (i <= 10000) print fila > reservas
    }
    close(reservas)
    close(grande)
}
' "$SALIDA/Aeropuertos.csv"

printf 'Archivos generados en: %s\n' "$SALIDA"
printf 'Aeropuertos: 50 | Vuelos: 1000 | Pasajeros: 5000\n'
printf 'Reservas: 10000 | Reservas_100000: 100000\n'
