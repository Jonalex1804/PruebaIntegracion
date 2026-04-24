# Integracion SaludVital con Apache Camel

Proyecto Maven en Java 17 que resuelve la integracion inicial entre Admisiones y Facturacion de SaludVital usando el patron File Transfer con Apache Camel.

## Objetivo

Procesar archivos CSV colocados en `data/input`, validar su estructura y moverlos segun el resultado:

- Archivos validos a `data/output`
- Copia historica de validos a `data/archive`
- Archivos invalidos a `data/error`

## Reglas de validacion

- Encabezado exacto: `patient_id,full_name,appointment_date,insurance_code`
- Cada fila debe tener 4 columnas
- No se permiten campos vacios
- `appointment_date` debe tener formato `YYYY-MM-DD`
- `insurance_code` debe ser `IESS`, `PRIVADO` o `NINGUNO`

## Estructura principal

- `src/main/java/com/saludvital/MainApp.java`: inicia Camel
- `src/main/java/com/saludvital/route/PreRegistrationRoute.java`: define la ruta File Transfer
- `src/main/java/com/saludvital/service/CsvValidationProcessor.java`: valida el contenido CSV
- `docs/openapi-pre-registrations.yaml`: contrato OpenAPI de la API futura

## Ejecucion

Requisitos:

- Java 17
- Maven 3.9 o compatible

Comando:

```bash
mvn compile exec:java
```

## Evidencia funcional

Puedes usar los archivos de ejemplo incluidos en `data/input`:

- `pre_registros_validos.csv`
- `pre_registros_invalidos.csv`
- `pre_registros_mixtos.csv`
- `pre_registros_bad_header.csv`

Al ejecutar el proyecto, Camel detecta cada CSV y lo enruta segun la validacion.

## API futura

El archivo `docs/openapi-pre-registrations.yaml` documenta una evolucion futura basada en REST para reemplazar gradualmente la integracion por archivos y mejorar trazabilidad, consulta y manejo de errores.
# Integracion SaludVital con Apache Camel

Este proyecto resuelve la primera fase del caso de la clinica SaludVital mediante integracion por transferencia de archivos usando Apache Camel. Tambien incluye el analisis del problema, el diseno del flujo y una propuesta de evolucion futura basada en API REST.

## 1. Analisis del caso

### 1.1 Problema principal de integracion

El problema principal es que Admisiones y Facturacion intercambian informacion de manera manual y sin control automatizado del ciclo de vida del archivo. Esto provoca reprocesamientos, perdida de archivos, falta de validacion consistente, errores en los datos que recibe Facturacion y poca trazabilidad sobre que archivo fue procesado, cuando y con que resultado.

En otras palabras, existe intercambio de datos, pero no existe una integracion confiable. El archivo CSV funciona como medio fisico de transporte, pero no hay reglas automáticas que aseguren validacion, respaldo, enrutamiento, registro de errores y prevencion de duplicados.

### 1.2 Justificacion del estilo File Transfer

El estilo File Transfer es razonable en el contexto actual porque:

1. Los sistemas ya generan y consumen archivos CSV.
2. No se requiere que ambos sistemas esten conectados en linea ni expongan APIs.
3. Es una opcion de bajo costo para una primera fase de integracion.
4. Permite automatizar el proceso existente sin redisenar por completo los sistemas legados.
5. Apache Camel ofrece capacidades nativas para detectar archivos, validarlos, moverlos, archivarlos y registrar eventos del flujo.

Es una solucion pragmatica para estabilizar el proceso actual antes de evolucionar a una integracion mas madura.

### 1.3 Riesgos y limitaciones frente a una API

1. No hay inmediatez real: los datos se transfieren por lotes y no en tiempo real.
2. La trazabilidad es mas limitada: aunque se puede mejorar con logs y carpetas, sigue siendo menos rica que una API con respuestas, identificadores y auditoria transaccional.
3. El manejo de errores es menos fino: si el archivo tiene errores, normalmente se rechaza el archivo completo o se complica el tratamiento parcial.
4. Existe riesgo de duplicados o reprocesamiento si no se controlan bien los nombres, bloqueos o movimientos del archivo.
5. La seguridad suele ser mas basica que en APIs modernas con autenticacion, autorizacion y cifrado por solicitud.

## 2. Diseno de la solucion File Transfer

### 2.1 Carpetas

- `data/input`: carpeta donde Admisiones deposita los CSV.
- `data/output`: carpeta con archivos validos listos para Facturacion.
- `data/archive`: respaldo historico de archivos validos procesados con timestamp.
- `data/error`: archivos invalidos o con error de procesamiento.

### 2.2 Flujo propuesto

```text
Sistema de Admisiones
        |
        v
   data/input
        |
        v
 Apache Camel detecta CSV
        |
        v
 Validacion de encabezado y filas
   |                        |
   | valido                 | invalido
   v                        v
data/output           data/error
   |
   v
data/archive (copia con timestamp)
```

### 2.3 Validaciones aplicadas

Se verifica que:

1. El encabezado sea exactamente `patient_id,full_name,appointment_date,insurance_code`.
2. Cada fila tenga exactamente 4 columnas.
3. Ningun campo este vacio.
4. `appointment_date` cumpla el formato `YYYY-MM-DD`.
5. `insurance_code` pertenezca a `IESS`, `PRIVADO` o `NINGUNO`.

### 2.4 Criterio de validez

Un archivo es valido solo si cumple todas las reglas anteriores. Si falla una sola, el archivo completo se considera invalido y se mueve a `data/error`.

### 2.5 Tratamiento de errores y reprocesamiento

1. Los errores de validacion envian el archivo a `data/error`.
2. Los errores inesperados de Camel tambien se enrutan a `data/error`.
3. El archivo se consume desde `data/input` con `delete=true`, por lo que no queda disponible para reproceso una vez que el flujo termina correctamente.
4. Los logs indican nombre del archivo, resultado y motivo del rechazo.

### 2.6 Archivado y trazabilidad

1. Todo archivo valido se copia a `data/archive`.
2. El archivo archivado se renombra con timestamp, por ejemplo `pre_registros_validos_2026-04-23_153010.csv`.
3. La trazabilidad basica se soporta con:
   - logs de Camel,
   - evidencia del archivo en `output`,
   - copia historica en `archive`,
   - evidencia de rechazo en `error`.

## 3. Implementacion con Apache Camel

### 3.1 Componentes principales

- `MainApp`: inicia Camel.
- `PreRegistrationRoute`: define la ruta File Transfer.
- `CsvValidationProcessor`: valida el CSV y calcula el nombre archivado.

### 3.2 Requisitos funcionales cubiertos

1. Detecta CSV en `data/input` usando endpoint `file:`.
2. Valida contenido y estructura.
3. Mueve archivos validos a `data/output`.
4. Archiva copia en `data/archive`.
5. Renombra archivado con timestamp.
6. Mueve invalidos a `data/error`.
7. Registra logs basicos.
8. Elimina el original de `input` para evitar reprocesamiento.

### 3.3 Ejecucion

Compilar:

```bash
mvn clean package
```

Ejecutar:

```bash
mvn exec:java
```

Cuando la aplicacion este corriendo, cualquier CSV colocado en `data/input` sera procesado automaticamente.

## 4. Evolucion futura mediante API

### 4.1 Propuesta de mejora

La parte que mas conviene optimizar con API es el envio de pre-registros validos desde Admisiones hacia Facturacion. Con una API, Facturacion podria consultar o recibir registros casi en tiempo real, con respuesta inmediata, validacion mas precisa, identificadores unicos por transaccion y mejor auditoria.

Una evolucion razonable seria mantener los archivos para cargas masivas o contingencia, pero usar API para los pre-registros diarios o confirmaciones inmediatas.

### 4.2 Diseno de API REST minima

**Recurso principal:** `pre-registrations`

**Endpoints propuestos:**

1. `POST /api/pre-registrations`
   - registra o envia un pre-registro desde Admisiones
2. `GET /api/pre-registrations/{patientId}`
   - consulta el ultimo pre-registro valido de un paciente
3. `GET /api/pre-registrations?appointmentDate=2026-04-23&status=VALID`
   - consulta pre-registros filtrados para Facturacion

**Ejemplo de request POST**

```json
{
  "patientId": "P1001",
  "fullName": "Maria Perez",
  "appointmentDate": "2026-04-23",
  "insuranceCode": "IESS"
}
```

**Ejemplo de response 201**

```json
{
  "preRegistrationId": "PR-20260423-0001",
  "status": "VALID",
  "message": "Pre-registro recibido correctamente"
}
```

**Codigos de estado sugeridos**

1. `201 Created`: pre-registro aceptado.
2. `400 Bad Request`: estructura o datos invalidos.
3. `404 Not Found`: recurso no encontrado.
4. `409 Conflict`: pre-registro duplicado.
5. `500 Internal Server Error`: error inesperado.

### 4.3 Contrato OpenAPI

La especificacion parcial se encuentra en `docs/openapi-pre-registrations.yaml`.

Este documento OpenAPI/Swagger debe incluir, como minimo, los siguientes elementos para que el contrato de la API futura sea claro y util:

1. **Informacion general de la API**
   - titulo de la API,
   - version,
   - descripcion funcional,
   - servidor base donde estaria disponible.

2. **Recursos y endpoints**
   - definicion del recurso principal `pre-registrations`,
   - endpoint `POST /api/pre-registrations` para registrar pre-registros,
   - endpoint `GET /api/pre-registrations` para consultar por filtros,
   - endpoint `GET /api/pre-registrations/{patientId}` para consulta puntual.

3. **Metodos HTTP y proposito**
   - `POST` para crear o enviar informacion,
   - `GET` para consultar informacion existente.

4. **Estructura de request y response**
   - JSON esperado de entrada,
   - JSON devuelto por la API,
   - campos obligatorios,
   - tipos de datos,
   - ejemplos de uso.

5. **Codigos de estado HTTP**
   - `201 Created` cuando el pre-registro es aceptado,
   - `400 Bad Request` cuando hay datos invalidos,
   - `404 Not Found` cuando no existe el recurso consultado,
   - `409 Conflict` cuando hay duplicidad,
   - `500 Internal Server Error` ante fallos inesperados.

6. **Esquemas reutilizables**
   - un esquema para la solicitud del pre-registro,
   - un esquema para la respuesta exitosa,
   - un esquema para el detalle consultado,
   - un esquema comun para errores.

7. **Coherencia con las reglas del negocio**
   - `appointmentDate` con formato `date`,
   - `insuranceCode` restringido a `IESS`, `PRIVADO` o `NINGUNO`,
   - identificador del paciente como dato obligatorio.

En este caso, el archivo OpenAPI no ejecuta nada por si mismo. Su funcion es documentar formalmente como deberia comportarse la API futura para que otro sistema o equipo pueda implementarla o consumirla sin ambiguedad.

En otras palabras, Apache Camel resuelve la integracion actual por archivos, mientras que OpenAPI deja definido el contrato de una integracion futura basada en servicios.

Si en la entrega se pide explicar que contiene el documento Swagger/OpenAPI, una redaccion valida seria la siguiente:

> El documento OpenAPI/Swagger describe el contrato de la API futura de pre-registros. En el se especifican los endpoints disponibles, los metodos HTTP, la estructura JSON de las solicitudes y respuestas, los codigos de estado y los esquemas de datos requeridos. Su objetivo es estandarizar la comunicacion entre sistemas y servir como base para una futura integracion basada en servicios.

## 5. Estructura del proyecto

```text
.
|-- pom.xml
|-- README.md
|-- docs/
|   `-- openapi-pre-registrations.yaml
|-- src/main/java/com/saludvital/
|   |-- MainApp.java
|   |-- route/PreRegistrationRoute.java
|   `-- service/CsvValidationProcessor.java
`-- data/
    |-- input/
    |-- output/
    |-- archive/
    `-- error/
```