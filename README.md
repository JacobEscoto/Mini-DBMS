# Mini DBMS

Sistema gestor de bases de datos en Java que almacena registros en disco, reutiliza los espacios libres mediante **Avail list** e indexa registros con **Árboles B**.

## Estructura de Proyecto
- `com.minidbms`: Arranque principal de la aplicación.
- `com.minidbms.modelo`: Entidades del dominio (`Metadata`, `Campo`, `Registro`, etc.).
- `com.minidbms.almacen`: Serialización binaria de metadata, registros e índices y E/S en disco.
- `com.minidbms.availlist`: Gestión de espacios libres y fusión de huecos contiguos.
- `com.minidbms.arbolb`: Implementación del Árbol B.
- `com.minidbms.gui`: Interfaz gráfica en Swing, acciones y utilidades visuales.
- `com.minidbms.controlador`: Controlador que se comunica entre el GUI y paquetes de modelo y almacen
- `com.minidbms.excepcion`: Validadores y excepciones personalizadas.

## Formato del Archivo de Datos

Se guardan 3 archivos diferentes en disco:

- **Archivo de Metadata:** Se guarda un archivo de metadata que contiene la firma y versión del formato, nombre del archivo, el siguiente id a utilizar al crear un campo, id de la llave primaria (referencia a la ID del campo), El arreglo de campos, índices y llaves foráneas (cada uno con su tamaño del arreglo) e información importante para el Avail List y contadores útiles para métricas. 
- **Archivo de Datos:** Almacena el encabezado inicial (firma, versión y puntero del Avail List), luego los bloques de registros en disco, cada bloque guarda su longitud total, si es activo o hueco y los valores codificados de los campos.
- **Archivo de Índice:** Guarda en disco la estructura del Árbol B asociado a la tabla, incluye la firma, grado, tipo de dato indexado y los nodos con sus claves y offsets que apuntan hacia los registros en el archivo de datos.

### Formato de Archivo de Datos
El archivo de datos se organiza en bloques de longitud variable.

| Offset | Tamaño | ¿Qué Guarda? |
|--------|---------|-------------|
| 0     | 8 bytes | Firma del archivo |
| 8     | 4 bytes | Versión del formato |
| 12    | 8 bytes | Un puntero hacia el primer hueco de la Avail List |
| 20    | Longitud variable | Los registros activos y huecos hasta el final del archivo |

### Formato de Registro
Un registro activo se guarda dentro de un bloque que se describe con etiquetas de límite al inicio y al final.

| Offset relativo | Tamaño | ¿Qué Guarda? |
|-----------------|---------|-------------|
| 0     | 4 bytes | El tamaño total del bloque |
| 4     | 1 byte  | El estado del bloque (ACTIVO) |
| 5     | 2 bytes | cantidad de campos definidos en el registro |
| 7    | Longitud variable | Valores de los campos. Por cada uno se escriben 4 bytes con su longitud (-1 si es nulo), luego siguen los bytes del valor |
| 7 + datos |  Mayor o igual a  0 bytes | Bytes de relleno cuando el registro reutiliza un hueco más grande que su tamaño mínimo |
| Tamaño - 4 | 4 bytes | Etiqueta de cierre |

### Formato de Hueco (Avail List)
| Offset relativo | Tamaño | ¿Qué Guarda? |
|-----------------|--------|--------------|
| 0   | 4 bytes | Tamaño total del hueco en bytes |
| 4   | 1 byte  | Estado del bloque (HUECO) |
| 5   | 8 bytes | Puntero al hueco anterior en la avail list |
| 13  | 8 bytes | Puntero al hueco siguiente en la avail list |
| 21  | Longitud variable | Espacio libre disponible (el tamaño del bloque - 25) hasta llegar a la etiqueta de cierre |
|  Tamaño - 4 | 4 bytes | Etiqueta de cierre (identificación de bloques libres al fusionar) |

### Formato del Archivo de Índice y Nodo de Árbol B
| Offset | Tamaño | ¿Qué Guarda? |
|--------|---------|-------------|
| 0      | 6 bytes | Firma del archivo de índice |
| 6      | 4 bytes | el grado del Árbol B |
| 10     | 4 bytes | El ordinal del tipo de dato indexado |
| 14     | 1 byte  | Bandera si existe raíz |
| 15     | Longitud variable | Serialización recursiva de los nodos (empieza por la raíz) | 

### Estructura de cada nodo del Árbol B
| Orden | Tamaño | ¿Qué Guarda? |
|-------|--------|--------------|
| 1     | 1 byte | Bandera que indica si un nodo es hoja o un nodo interno |
| 2     | 4 bytes | Cantidad de llaves almacenadas en el nodo |
| 3     | Longitud variable | Arreglo de (llave, offset). Cada uno guarda el valor de la llave junto al offset del registro en el archivo `.dat` |
| 4     | Longitud variable | Si el nodo no es hoja se escribe recursivamente sus nodos hijos (izquierda a derecha) |

## Instalación
Guía de instalación y ejecución del proyecto

### Requisitos
- [Apache Maven](https://maven.apache.org/install.html)
- [Java SE JDK 25](https://www.oracle.com/java/technologies/javase/jdk25-archive-downloads.html)

### 1. Clonar Repositorio
```bash
git clone https://github.com/JacobEscoto/Mini-DBMS.git
cd Mini-DBMS
```

### 2. Compilar
```bash
mvn clean compile
```

### 3. Ejecutar el proyecto
```bash
mvn exec:java -Dexec.mainClass="com.minidbms.App"
```

## Generador de Datos de Prueba

Para generar los archivos de prueba `.csv`:

```bash
bash test_files/generator.sh
```
Los archivos se almacenan en `test_files/test_csv/`.
Se generan 50 aeropuertos, 1000 vuelos, 5000 pasajeros y archivos de 10000 y 100000 reservas.
