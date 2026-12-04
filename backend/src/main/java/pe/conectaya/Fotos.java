package pe.conectaya;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
class Fotos {
    private final Consultas db;

    Fotos(Consultas db) {
        this.db = db;
    }

    record Imagen(String tipo, byte[] bytes) {}
    record Seleccion(Imagen portada, List<String> conservar, List<Imagen> agregar) {}

    static Imagen leer(MultipartFile archivo) throws IOException {
        if (archivo == null || archivo.isEmpty()) throw new Fallo(400, "Selecciona una imagen");
        if (archivo.getSize() > 3 * 1024 * 1024) throw new Fallo(400, "Cada imagen admite hasta 3 MB");
        byte[] bytes = archivo.getBytes();
        var firma = java.util.HexFormat.of().formatHex(bytes, 0, Math.min(12, bytes.length));
        String tipo;
        if (firma.startsWith("ffd8ff")) tipo = "image/jpeg";
        else if (firma.startsWith("89504e470d0a1a0a")) tipo = "image/png";
        else if (firma.length() == 24 && firma.startsWith("52494646") && firma.endsWith("57454250")) tipo = "image/webp";
        else throw new Fallo(400, "Usa imágenes JPG, PNG o WebP");
        return new Imagen(tipo, bytes);
    }

    static Seleccion preparar(MultipartFile portada, List<String> anteriores, List<MultipartFile> nuevas) throws IOException {
        var conservar = anteriores == null ? List.<String>of() : anteriores;
        var agregar = nuevas == null ? List.<MultipartFile>of() : nuevas;
        if (conservar.size() + agregar.size() > 6 || new HashSet<>(conservar).size() != conservar.size()) {
            throw new Fallo(400, "El álbum admite hasta 6 fotos distintas");
        }
        var imagenes = new java.util.ArrayList<Imagen>();
        for (var archivo : agregar) imagenes.add(leer(archivo));
        return new Seleccion(portada == null ? null : leer(portada), conservar, imagenes);
    }

    @Transactional
    public Map<String, Object> guardarServicio(long profesional, Long id, Map<String, Object> datos, Seleccion fotos) {
        if (id == null && (fotos.portada() == null || !fotos.conservar().isEmpty())) {
            throw new Fallo(400, "Agrega una foto principal para publicar el servicio");
        }
        var servicio = id == null ? db.servicioCrear(profesional, datos)
            : Datos.encontrado(db.servicioEditar(id, profesional, datos), "Servicio no encontrado");
        Object servicioId = servicio.get("id");
        if (fotos.portada() != null) {
            db.write("DELETE FROM fotos_servicio WHERE servicio=$1 AND posicion=0", servicioId);
            insertar(servicioId, 0, fotos.portada());
        } else if (db.one("SELECT id FROM fotos_servicio WHERE servicio=$1 AND posicion=0", servicioId) == null) {
            throw new Fallo(400, "Agrega una foto principal para guardar el servicio");
        }

        var anteriores = db.rows("SELECT id FROM fotos_servicio WHERE servicio=$1 AND posicion>0", servicioId);
        var existentes = anteriores.stream().map(f -> f.get("id").toString()).toList();
        if (!existentes.containsAll(fotos.conservar())) throw new Fallo(409, "El álbum cambió. Cierra y vuelve a abrir el editor.");
        for (String anterior : existentes) {
            if (!fotos.conservar().contains(anterior)) db.write("DELETE FROM fotos_servicio WHERE id=$1::uuid", anterior);
        }
        int posicion = 1;
        for (String anterior : fotos.conservar()) {
            db.write("UPDATE fotos_servicio SET posicion=$2 WHERE id=$1::uuid", anterior, posicion++);
        }
        for (Imagen imagen : fotos.agregar()) insertar(servicioId, posicion++, imagen);
        return servicio;
    }

    private void insertar(Object id, int posicion, Imagen imagen) {
        db.write("INSERT INTO fotos_servicio(servicio,posicion,tipo,contenido) VALUES($1,$2,$3,$4)",
            id, posicion, imagen.tipo(), imagen.bytes());
    }

    String guardarPerfil(long id, Imagen imagen) {
        return db.one("""
            INSERT INTO fotos_usuario(usuario,tipo,contenido) VALUES($1,$2,$3)
            ON CONFLICT(usuario) DO UPDATE SET id=gen_random_uuid(),tipo=EXCLUDED.tipo,contenido=EXCLUDED.contenido
            RETURNING id
            """, id, imagen.tipo(), imagen.bytes()).get("id").toString();
    }

    List<Map<String, Object>> album(Object id) {
        return db.rows("SELECT id FROM fotos_servicio WHERE servicio=$1 AND posicion>0 ORDER BY posicion", id);
    }

    Map<String, Object> obtener(UUID id) {
        return db.one("""
            SELECT tipo,contenido FROM fotos_servicio WHERE id=$1
            UNION ALL SELECT f.tipo,f.contenido FROM fotos_usuario f
            JOIN usuarios u ON u.id_usuario=f.usuario WHERE f.id=$1 AND u.estado='activo'
            """, id);
    }
}
