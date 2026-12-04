package pe.conectaya;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@SpringBootApplication
public class ConectaYa {
    public static void main(String[] args) {
        SpringApplication.run(ConectaYa.class, args);
    }

    @Bean
    WebMvcConfigurer web(Sesiones sesiones) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(sesiones).addPathPatterns("/api/**");
            }

            @Override
            public void addResourceHandlers(ResourceHandlerRegistry registry) {
                registry.addResourceHandler("/**").addResourceLocations(Path.of("../frontend/dist").toAbsolutePath().normalize().toUri().toString().replaceFirst("/?$", "/"));
            }
        };
    }

    @Bean
    ApplicationRunner base(JdbcTemplate jdbc, TransactionTemplate transaccion,
                           @Value("${app.inicializar}") boolean inicializar,
                           @Value("${app.demo}") boolean demo,
                           @Value("${app.subidas}") String subidas) {
        return args -> {
            String mejoras = leerSql("mejoras.sql");
            String esquema = inicializar ? leerSql("ConectaYA.sql") : "";
            String extras = inicializar ? leerSql("extras.sql") : "";
            String datos = demo ? leerSql("demo.sql") : "";
            transaccion.executeWithoutResult(estado -> {
                jdbc.execute("SELECT pg_advisory_xact_lock(24911863)");
                if (inicializar) {
                    var existe = jdbc.queryForObject("SELECT to_regclass('public.usuarios') IS NOT NULL", Boolean.class);
                    if (!Boolean.TRUE.equals(existe)) jdbc.execute(esquema);
                    jdbc.execute(extras);
                }
                jdbc.execute(mejoras);
                if (demo) jdbc.execute(datos);
            });
            if (demo) {
                Path carpeta = Files.createDirectories(Path.of(subidas));
                Path archivo = carpeta.resolve("demo.pdf");
                if (Files.notExists(archivo)) Files.copy(Path.of("sql", "demo.pdf"), archivo);
            }
        };
    }

    private String leerSql(String archivo) throws IOException {
        return Files.readString(Path.of("sql", archivo));
    }
}
