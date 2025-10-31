package com.agrotech;

import org.apache.camel.builder.RouteBuilder;
import javax.sql.DataSource;
import java.util.List;
import java.util.Map;

public class Routes extends RouteBuilder {

    private final DataSource dataSource;

    public Routes(DataSource ds) {
        this.dataSource = ds;
    }

    // Detecta encabezado y limpia BOM
    private static boolean esFilaDatos(List<?> row) {
        if (row == null || row.size() < 4) return false;
        String first = String.valueOf(row.get(0)).replace("\uFEFF", "").trim();
        return !first.equalsIgnoreCase("id_sensor");
    }

    @Override
    public void configure() {

        // 0) Crear tabla si no existe
        from("timer:dbInit?repeatCount=1")
            .setBody(constant(
                "CREATE TABLE IF NOT EXISTS lecturas (" +
                " id_sensor VARCHAR(10)," +
                " fecha TEXT," +
                " humedad DOUBLE," +
                " temperatura DOUBLE)"
            ))
            .to("jdbc:sharedDS")
            .log("[DB] Tabla creada o ya existente.");

        // 1) FILE TRANSFER: leer CSV -> objetos -> JSON -> AgroAnalyzer
        from("file:.?fileName=sensores.csv&noop=false&move=logs/.processed/sensores-${date:now:yyyyMMdd-HHmmss}.csv")
            .routeId("file-transfer")
            .log("[FILE] Archivo recibido: ${header.CamelFileName}")
            .unmarshal().csv()
            .split(body())
                .filter(exchange -> {
                    @SuppressWarnings("unchecked")
                    List<?> row = exchange.getIn().getBody(List.class);
                    return esFilaDatos(row);
                })
                .process(exchange -> {
                    @SuppressWarnings("unchecked")
                    List<?> row = exchange.getIn().getBody(List.class);
                    String id    = String.valueOf(row.get(0)).replace("\uFEFF","").trim();
                    String fecha = String.valueOf(row.get(1)).trim();
                    double hum   = Double.parseDouble(String.valueOf(row.get(2)).trim());
                    double temp  = Double.parseDouble(String.valueOf(row.get(3)).trim());
                    var lectura = new com.agrotech.model.Lectura(id, fecha, hum, temp);
                    exchange.getIn().setBody(lectura);
                })
                .marshal().json()
                .log("[FILE->JSON] ${body}")
                .to("seda:agroAnalyzer.in")
            .end();

        // 2) SHARED DATABASE: insertar lecturas (INSERT directo)
        from("seda:agroAnalyzer.in")
            .routeId("agro-analyzer")
            .unmarshal().json(com.agrotech.model.Lectura.class)
            .process(e -> {
                var l = (com.agrotech.model.Lectura) e.getIn().getBody();
                String sql = String.format(
                    "INSERT INTO lecturas (id_sensor, fecha, humedad, temperatura) VALUES ('%s','%s',%s,%s)",
                    l.getId_sensor(), l.getFecha(), l.getHumedad(), l.getTemperatura()
                );
                e.getIn().setBody(sql);
                e.getIn().removeHeader("CamelJdbcParameters");
            })
            .to("jdbc:sharedDS")
            .log("[DB] Insert OK -> ${body}");

        // 3) FieldControl: consultar últimos valores cada 10s
        from("timer:fieldcontrol?period=10000")
            .routeId("fieldcontrol-reader")
            .setBody(constant("SELECT DISTINCT id_sensor FROM lecturas"))
            .to("jdbc:sharedDS")
            .split(body())
                .process(e -> {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> row = (Map<String, Object>) e.getIn().getBody();
                    String id = String.valueOf(row.values().iterator().next());
                    e.getIn().setHeader("id_sensor", id);
                })
                .setBody(simple("SELECT * FROM lecturas WHERE id_sensor='${header.id_sensor}' ORDER BY fecha DESC LIMIT 1"))
                .to("jdbc:sharedDS")
                .log("[FIELDCONTROL] Ultima lectura ${header.id_sensor}: ${body}")
            .end();

        // 4) RPC simulado
        from("timer:rpcClient?period=15000")
            .routeId("rpc-cliente")
            .setBody(constant("S001"))
            .setHeader("id_sensor", simple("${body}"))
            .log("[CLIENTE] Solicitando lectura del sensor ${header.id_sensor}")
            .toD("direct:rpc.obtenerUltimo?timeout=2000")
            .log("[CLIENTE] Respuesta recibida: ${body}");

        from("direct:rpc.obtenerUltimo")
            .routeId("rpc-servidor")
            .log("[SERVIDOR] Solicitud recibida para sensor ${header.id_sensor}")
            .bean(ServicioAnalitica.class, "getUltimoValor");
    }
}