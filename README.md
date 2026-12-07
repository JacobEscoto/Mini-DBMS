# Mini DBMS

Sistema gestor de bases de datos con la capacidad de manejar archivos en disco sin cargar toda la información a la memoria RAM.

## Funciones principales
- **Manejo de Archivos:** Crear archivo, abrir archivo, guardar archivo y cerrar archivo (cada uno con su atajo de teclado para mayor accesibilidad)
- **Manejo de Campos:** Crear campos, eliminar campo, renombrar un campo. Si un campo es de tipo `TEXTO` entonces se puede reducir la longitud máxima del texto.

## Estructura de Carpetas
- `com.minidbms`:
  - Contiene únicamente la clase principal para el arranque de la aplicación.
- `com.minidbms.gui`:
  - Agrupa las vistas y componentes de la interfaz gráfica de usuario (pantallas y menús).
- `com.minidbms.modelo`:
  - Define las estructuras de datos, clases de metadatos y la representación lógica de los registros.
- `com.minidbms.excepcion`:
  - Excepciones personalizadas para manejo de registros, campos y archivos.
- `com.minidbms.utilidad`:
  - Clases utilitarias de apoyo para la lógica de la aplicación.

## Archivos & Clases de Utilidad

- Record `ResultadoBusqueda`: Un archivo read-only que guarda la posicion y el nodo luego de realizar el procedimiento de búsqueda en un `NodoB`.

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
