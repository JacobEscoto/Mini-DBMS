# Mini DBMS

Sistema gestor de bases de datos con la capacidad de manejar archivos en disco sin cargar toda la información a la memoria RAM.

## Funciones principales
- **Manejo de Archivos:** Crear, abrir, guardar y cerrar archivos (incluye atajos de teclado).
- **Gestión de Campos:** Crear, listar, renombrar, cambiar tipo, reducir longitud máxima a campos `TEXTO` y eliminar campos.

## Estructura de Carpetas
- `com.minidbms`:
  - Contiene únicamente la clase principal para el arranque de la aplicación.
- `com.minidbms.gui`:
  - Agrupa las vistas y componentes de la interfaz gráfica en Swing.
- `com.minidbms.gui.acciones`:
  - Controlador principal de la aplicación.
- `com.minidbms.gui.utilidad`:
  - Paleta de colores y utilidades para el estilo visual de la interfaz.
- `com.minidbms.modelo`:
  - Define las estructuras de datos, clases de metadatos y la representación lógica de los registros.
- `com.minidbms.arbolb`:
  - Implementación del Árbol B.
- `com.minidbms.excepcion`:
  - Excepciones personalizadas para validación de registros, campos y archivos.
- `com.minidbms.utilidad`:
  - Clases utilitarias de validación de texto.

## Archivos en Disco
1. **Archivo de Metadata:** Se guarda la firma de archivo propio `DBMS-AFJ`, la versión, definición de campos, llave primaria, llaves fóraneas, entre otros; de manera estructurada.
2. **Archivo de Registros**

## Archivos & Clases de Utilidad
- **Record `ResultadoBusqueda`:** Estructura que guarda la referencia al `NodoB` y la posición donde se encuentra una llave luego de una búsqueda (read-only).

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
