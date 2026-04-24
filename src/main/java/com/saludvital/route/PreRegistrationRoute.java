package com.saludvital.route;

import com.saludvital.service.CsvValidationProcessor;
import org.apache.camel.LoggingLevel;
import org.apache.camel.builder.RouteBuilder;

public class PreRegistrationRoute extends RouteBuilder {

    private final String basePath;

    public PreRegistrationRoute(String basePath) {
        this.basePath = basePath;
    }

    @Override
    public void configure() {
        onException(Exception.class)
            .handled(true)
            .log(LoggingLevel.ERROR, "Error inesperado procesando ${header.CamelFileName}: ${exception.message}")
            .toD("file:" + basePath + "/error?fileName=${header.CamelFileName}");

        from("file:" + basePath + "/input?include=.*\\.csv&delete=true&readLock=changed&readLockCheckInterval=1000&readLockTimeout=10000")
            .routeId("pre-registration-file-transfer")
            .log("Archivo detectado: ${header.CamelFileName}")
            .process(new CsvValidationProcessor())
            .choice()
                .when(header("ValidationStatus").isEqualTo("VALID"))
                    .log("Archivo valido: ${header.CamelFileName}. Se envia a output y archive")
                    .multicast()
                        .toD("file:" + basePath + "/output?fileName=${header.CamelFileName}")
                        .toD("file:" + basePath + "/archive?fileName=${header.ArchiveFileName}")
                    .endChoice()
                .otherwise()
                    .log(LoggingLevel.WARN, "Archivo invalido: ${header.CamelFileName}. Motivo: ${header.ValidationMessage}")
                    .toD("file:" + basePath + "/error?fileName=${header.CamelFileName}")
            .end();
    }
}