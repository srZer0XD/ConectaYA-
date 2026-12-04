package pe.conectaya;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
class FotosController {
    private final Fotos fotos;

    FotosController(Fotos fotos) {
        this.fotos = fotos;
    }

    @GetMapping("/fotos/{id}")
    public ResponseEntity<byte[]> imagen(@PathVariable UUID id) {
        var foto = Datos.encontrado(fotos.obtener(id), "Foto no encontrada");
        return ResponseEntity.ok().contentType(MediaType.parseMediaType((String) foto.get("tipo")))
            .header("X-Content-Type-Options", "nosniff").cacheControl(CacheControl.noStore())
            .body((byte[]) foto.get("contenido"));
    }

    @PutMapping("/usuarios/foto")
    @Acceso("cliente")
    public Object fotoCliente(@RequestAttribute("cuenta") Sesiones.Usuario u, @RequestParam MultipartFile archivo) throws IOException {
        return guardar(u, archivo);
    }

    @PutMapping("/profesionales/foto")
    @Acceso("profesional")
    public Object fotoProfesional(@RequestAttribute("cuenta") Sesiones.Usuario u, @RequestParam MultipartFile archivo) throws IOException {
        return guardar(u, archivo);
    }

    private Object guardar(Sesiones.Usuario u, MultipartFile archivo) throws IOException {
        return Map.of("foto_id", fotos.guardarPerfil(u.id(), Fotos.leer(archivo)));
    }
}
