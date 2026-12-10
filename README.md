# Mini DBMS

Sistema gestor de bases de datos en Java que almacena registros en disco, reutiliza los espacios libres mediante **Avail list** e indexa registros con Árboles B.

## Estructura de Proyecto
- `com.minidbms`: Arranque principal de la aplicación.
- `com.minidbms.modelo`: Entidades del dominio (`Metadata`, `Campo`, `Registro`, etc.).
- `com.minidbms.almacen`: Serialización binaria de registros y E/S en disco.
- `com.minidbms.availlist`: Gestión de espacios libres y fusión de huecos contiguos.
- `com.minidbms.btree`: Implementación del Árbol B.
- `com.minidbms.gui`: Interfaz gráfica en Swing, acciones y utilidades visuales.
- `com.minidbms.utilidad` y `com.minidbms.excepcion`: Validadores y excepciones personalizadas.

## Formato de Metadata
La metadata se guarda en un archivo de texto estructurado por secciones que describen el estado de cada tabla y el esquema. Siempre inicia con la firma `DBMS-AFJ`.

**Ejemplo:**
```ini
DBMS-AFJ
[ARCHIVO]
Nombre=vuelos
Version=1
CampoSiguienteId=4
[LLAVE_PRIMARIA]
Campo=1
[CAMPOS]
1|VueloID|ENTERO|true|
2|NumeroVuelo|TEXTO|8|true|
3|OrigenID|TEXTO|3|true|
[INDICES]
1|6|true|vuelos-pk_VueloID.idx
[LLAVES_FORANEAS]
3|aeropuertos|1
[AVAIL_LIST]
Inicio=-1
Politica=FIRST_FIT
TamanioMinimoHueco=25
[CONTADORES]
RegistrosActivos=0
RegistrosEliminados=0
BytesLibres=0
```

## Instalación
Guía de instalación y ejecución del proyecto

### Requisitos
- [Apache Maven](https://maven.apache.org/install.html)
- [Java SE JDK 25](https://www.oracle.com/java/technologies/javase/jdk25-archive-downloads.html)

### Opción A. Instalación Manual

#### 1. Clonar Repositorio
```bash
git clone https://github.com/JacobEscoto/Mini-DBMS.git
cd Mini-DBMS
```

#### 2. Compilar
```bash
mvn clean compile
```

#### 3. Ejecutar el proyecto
```bash
mvn exec:java -Dexec.mainClass="com.minidbms.App"
```

### Opción B. Ejecutar Shell Script

```bash
./scripts/run.sh
```
