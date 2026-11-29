package cl.bancocloud.analitica;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import cl.bancocloud.eventos.EventConfiguration;
@SpringBootApplication @Import(EventConfiguration.class)
public class Application { public static void main(String[] args) { SpringApplication.run(Application.class,args); } }
