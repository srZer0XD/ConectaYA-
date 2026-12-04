package pe.conectaya;

import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
class InicioController {
    @GetMapping("/")
    String inicio() {
        if (!Files.isRegularFile(Path.of("../frontend/dist/index.html"))) {
            throw new Fallo(404, "Abre la URL de Vite o compila el frontend para servirlo desde Spring Boot");
        }
        return "forward:/index.html";
    }
}
