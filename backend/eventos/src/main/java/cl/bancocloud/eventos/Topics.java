package cl.bancocloud.eventos;
public final class Topics {
 private Topics() {}
 public static final String BENEFICIOS="banco.beneficios.v1";
 public static final String INSCRIPCIONES="banco.inscripciones.v1";
 public static final String EXCHANGE="banco.notificaciones";
 public static final String QUEUE="banco.notificaciones.inscripciones";
 public static final String DLX="banco.notificaciones.dlx";
 public static final String DLQ=QUEUE+".dlq";
}
