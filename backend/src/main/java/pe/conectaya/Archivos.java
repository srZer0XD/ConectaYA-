package pe.conectaya;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import static pe.conectaya.Datos.*;

@Service
class Archivos {
    private final Path carpeta;
    private final Consultas db;

    Archivos(Consultas db, @Value("${app.subidas}") String ruta) {
        this.db = db;
        carpeta = Path.of(ruta).toAbsolutePath().normalize();
    }

    Map<String, Object> guardar(long profesional, String tipo, String numero, MultipartFile archivo) throws IOException {
        tipo = txt(tipo).toUpperCase(Locale.ROOT);
        numero = txt(numero);
        if (!List.of("DNI", "RUC", "CERTIFICADO", "OTRO").contains(tipo)) throw new Fallo(400, "Tipo de documento inválido");
        if (numero.isEmpty() || numero.length() > 30) throw new Fallo(400, "Escribe el número del documento (máximo 30 caracteres)");
        if (tipo.equals("DNI") && !numero.matches("\\d{8}")) throw new Fallo(400, "El DNI debe tener 8 dígitos");
        if (tipo.equals("RUC") && !numero.matches("\\d{11}")) throw new Fallo(400, "El RUC debe tener 11 dígitos");
        if (archivo.isEmpty()) throw new Fallo(400, "Adjunta un archivo PDF, JPG o PNG");
        String extension;
        try (var bytes = archivo.getInputStream()) {
            String firma = java.util.HexFormat.of().formatHex(bytes.readNBytes(8));
            if (firma.startsWith("255044462d")) extension = ".pdf";
            else if (firma.startsWith("ffd8ff")) extension = ".jpg";
            else if (firma.startsWith("89504e470d0a1a0a")) extension = ".png";
            else throw new Fallo(400, "Solo se permiten archivos PDF, JPG o PNG");
        }
        Files.createDirectories(carpeta);
        Path destino = carpeta.resolve(UUID.randomUUID() + extension);
        boolean guardado = false;
        try {
            archivo.transferTo(destino);
            var doc = db.documentoProfesionalCrear(profesional, tipo, numero, destino.getFileName().toString());
            if (doc == null) throw new Fallo(409, "Ese documento ya está registrado por otro profesional");
            guardado = true;
            return doc;
        } finally {
            if (!guardado) Files.deleteIfExists(destino);
        }
    }

    ResponseEntity<FileSystemResource> abrir(long id, Sesiones.Usuario u) throws IOException {
        var d = db.documentoProfesionalPorId(id);
        if (d == null || (!"administrador".equals(u.rol()) && !coincide(d.get("profesional_id"), u.proId()))) {
            throw new Fallo(404, "Documento no encontrado");
        }
        String nombre = Path.of(d.get("archivo_url").toString()).getFileName().toString();
        Path archivo = carpeta.resolve(nombre);
        if (!Files.isRegularFile(archivo, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            throw new Fallo(404, "El archivo ya no está disponible");
        }
        String tipo = nombre.toLowerCase(Locale.ROOT).endsWith(".pdf") ? "application/pdf"
            : nombre.toLowerCase(Locale.ROOT).endsWith(".png") ? "image/png" : "image/jpeg";
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(tipo)).cacheControl(CacheControl.noStore())
            .header("X-Content-Type-Options", "nosniff").body(new FileSystemResource(archivo));
    }
}
