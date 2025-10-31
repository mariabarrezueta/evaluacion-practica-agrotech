package com.agrotech.model;

public class Lectura {
    private String id_sensor;
    private String fecha;
    private Double humedad;
    private Double temperatura;

    public Lectura() {}

    public Lectura(String id_sensor, String fecha, Double humedad, Double temperatura) {
        this.id_sensor = id_sensor;
        this.fecha = fecha;
        this.humedad = humedad;
        this.temperatura = temperatura;
    }

    public String getId_sensor() { return id_sensor; }
    public void setId_sensor(String id_sensor) { this.id_sensor = id_sensor; }

    public String getFecha() { return fecha; }
    public void setFecha(String fecha) { this.fecha = fecha; }

    public Double getHumedad() { return humedad; }
    public void setHumedad(Double humedad) { this.humedad = humedad; }

    public Double getTemperatura() { return temperatura; }
    public void setTemperatura(Double temperatura) { this.temperatura = temperatura; }

    @Override
    public String toString() {
        return "Lectura{" +
                "id_sensor='" + id_sensor + '\'' +
                ", fecha='" + fecha + '\'' +
                ", humedad=" + humedad +
                ", temperatura=" + temperatura +
                '}';
    }
}
