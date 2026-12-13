# Mini DBMS

Sistema gestor de bases de datos en Java que almacena registros en disco, reutiliza los espacios libres mediante **Avail list** e indexa registros con **Árboles B**.

## Estructura de Proyecto
- `com.minidbms`: Arranque principal de la aplicación.
- `com.minidbms.modelo`: Entidades del dominio (`Metadata`, `Campo`, `Registro`, etc.).
- `com.minidbms.almacen`: Serialización binaria de registros y E/S en disco.
- `com.minidbms.availlist`: Gestión de espacios libres y fusión de huecos contiguos.
- `com.minidbms.arbolb`: Implementación del Árbol B.
- `com.minidbms.gui`: Interfaz gráfica en Swing, acciones y utilidades visuales.
- `com.minidbms.controlador`: Controlador que se comunica entre el GUI y paquetes de modelo y almacen
- `com.minidbms.utilidad` y `com.minidbms.excepcion`: Validadores y excepciones personalizadas.

## Formato del Archivo de Datos

Se guardan 3 archivos diferentes en disco:

- **Archivo de Metadata:** Se guarda un archivo de metadata que contiene la firma y versión del formato, nombre del archivo, el siguiente id a utilizar al crear un campo, id de la llave primaria (referencia a la ID del campo), El arreglo de campos, índices y llaves foráneas (cada uno con su tamaño del arreglo) e información importante para el Avail List y contadores útiles para métricas. 
- **Archivo De Datos:** Almacena el encabezado inicial (firma, versión y puntero del Avail List), luego los bloques de registros en disco, cada bloque guarda su longitud total, si es activo o hueco y los valores codificados de los campos.
- **Archivo de Índice:** Guarda en disco la estructura del Árbol B asociado a la tabla, incluye la firma, grado, tipo de dato indexado y los nodos con sus claves y offsets que apuntan hacia los registros en el archivo de datos.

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
