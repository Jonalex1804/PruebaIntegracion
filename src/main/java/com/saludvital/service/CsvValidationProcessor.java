package com.saludvital.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Set;
import org.apache.camel.Exchange;
import org.apache.camel.Processor;

public class CsvValidationProcessor implements Processor {

    private static final String EXPECTED_HEADER = "patient_id,full_name,appointment_date,insurance_code";
    private static final Set<String> ALLOWED_INSURANCE_CODES = Set.of("IESS", "PRIVADO", "NINGUNO");
    private static final DateTimeFormatter INPUT_DATE_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final DateTimeFormatter ARCHIVE_TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss");

    @Override
    public void process(Exchange exchange) {
        String fileName = exchange.getIn().getHeader(Exchange.FILE_NAME, String.class);
        String body = exchange.getIn().getBody(String.class);

        ValidationResult result = validate(body);

        exchange.getIn().setHeader("ValidationStatus", result.valid() ? "VALID" : "INVALID");
        exchange.getIn().setHeader("ValidationMessage", result.message());
        exchange.getIn().setHeader("ArchiveFileName", buildArchiveName(fileName));
    }

    private ValidationResult validate(String body) {
        if (body == null || body.isBlank()) {
            return new ValidationResult(false, "El archivo esta vacio");
        }

        List<String> lines = body.lines()
            .map(String::trim)
            .filter(line -> !line.isEmpty())
            .toList();

        if (lines.isEmpty()) {
            return new ValidationResult(false, "El archivo no contiene filas utiles");
        }

        if (!EXPECTED_HEADER.equals(lines.get(0))) {
            return new ValidationResult(false, "Encabezado invalido");
        }

        if (lines.size() == 1) {
            return new ValidationResult(false, "El archivo no contiene registros de pacientes");
        }

        for (int index = 1; index < lines.size(); index++) {
            String[] columns = lines.get(index).split(",", -1);
            int rowNumber = index + 1;

            if (columns.length != 4) {
                return new ValidationResult(false, "La fila " + rowNumber + " no tiene 4 columnas");
            }

            String patientId = columns[0].trim();
            String fullName = columns[1].trim();
            String appointmentDate = columns[2].trim();
            String insuranceCode = columns[3].trim();

            if (patientId.isEmpty() || fullName.isEmpty() || appointmentDate.isEmpty() || insuranceCode.isEmpty()) {
                return new ValidationResult(false, "La fila " + rowNumber + " contiene campos vacios");
            }

            if (!isValidDate(appointmentDate)) {
                return new ValidationResult(false, "La fila " + rowNumber + " tiene appointment_date invalida");
            }

            if (!ALLOWED_INSURANCE_CODES.contains(insuranceCode)) {
                return new ValidationResult(false, "La fila " + rowNumber + " tiene insurance_code invalido");
            }
        }

        return new ValidationResult(true, "Archivo valido");
    }

    private boolean isValidDate(String appointmentDate) {
        try {
            LocalDate.parse(appointmentDate, INPUT_DATE_FORMAT);
            return true;
        } catch (DateTimeParseException exception) {
            return false;
        }
    }

    private String buildArchiveName(String fileName) {
        int extensionIndex = fileName.lastIndexOf('.');
        String baseName = extensionIndex >= 0 ? fileName.substring(0, extensionIndex) : fileName;
        String extension = extensionIndex >= 0 ? fileName.substring(extensionIndex) : ".csv";
        return baseName + "_" + LocalDateTime.now().format(ARCHIVE_TIMESTAMP) + extension;
    }

    private record ValidationResult(boolean valid, String message) {
    }
}