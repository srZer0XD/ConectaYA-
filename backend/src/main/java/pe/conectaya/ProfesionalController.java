package pe.conectaya;

import java.util.List;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.transaction.annotation.Transactional;
import java.util.Map;
import java.util.ArrayList;
import java.math.BigDecimal;
import java.util.HashSet;
import org.springframework.web.multipart.MultipartFile;
import java.util.LinkedHashMap;
import org.springframework.web.bind.annotation.*;
import static pe.conectaya.Datos.*;

@RestController
@RequestMapping("/api")
class ProfesionalController {
    private final Consultas db;
    private final Archivos archivos;

    private final Fotos fotos;
    private final ObjectMapper json;

    ProfesionalController(Consultas db, Archivos archivos, Fotos fotos, ObjectMapper json) {
        this.fotos = fotos;
        this.json = json;
        this.db = db;
        this.archivos = archivos;
    }

    @GetMapping("/profesionales/documentos")
    @Acceso("profesional")
    public Object misDocumentos(@RequestAttribute("cuenta") Sesiones.Usuario u) {
        return db.documentoProfesionalPorProfesional(u.proId());
    }

    @PostMapping("/profesionales/documentos")
    @Acceso("profesional")
    public Object subirDocumento(@RequestAttribute("cuenta") Sesiones.Usuario u, @RequestParam String tipo, @RequestParam String numero, @RequestParam MultipartFile archivo) throws java.io.IOException {
        return creado(archivos.guardar(u.proId(), tipo, numero, archivo));
    }

    @GetMapping("/documentos/{id}/archivo")
    @Acceso
    public Object verDocumento(@RequestAttribute("cuenta") Sesiones.Usuario u, @PathVariable("id") long id) throws java.io.IOException {
        return archivos.abrir(id, u);
    }

    @GetMapping("/profesionales/yo")
    @Acceso("profesional")
    public Object yo(@RequestAttribute("cuenta") Sesiones.Usuario u) {
        return db.profesionalPropio(u.proId());
    }

    @Transactional
    @PutMapping("/profesionales/perfil")
    @Acceso("profesional")
    public Object editarPerfil(@RequestAttribute("cuenta") Sesiones.Usuario u, @RequestBody Map<String, Object> b) {
        var perfil = new LinkedHashMap<String, Object>();
        perfil.put("titulo", opcional(b, "titulo"));
        perfil.put("descripcion", opcional(b, "descripcion"));
        if (txt(perfil.get("titulo")).length() > 120) throw new Fallo(400, "El título no puede superar los 120 caracteres");
        if (!txt(b.get("experiencia_anios")).isEmpty()) {
            perfil.put("experiencia_anios", entero(b.get("experiencia_anios"), 0, 80, "Experiencia inválida (0 a 80 años)"));
        }
        var ubicacion = List.of(txt(b.get("direccion")), txt(b.get("distrito")),
            txt(b.get("provincia")), txt(b.get("departamento")));
        long llenos = ubicacion.stream().filter(v -> !v.isEmpty()).count();
        if (llenos > 0 && llenos < 4) throw new Fallo(400, "Completa dirección, distrito, provincia y departamento");
        if (ubicacion.getFirst().length() > 250 || ubicacion.subList(1, 4).stream().anyMatch(v -> v.length() > 100)) {
            throw new Fallo(400, "Alguno de los datos de ubicación es demasiado largo");
        }
        var identidad = new LinkedHashMap<>(b);
        if (b.containsKey("contacto_correo")) identidad.putIfAbsent("correo", b.get("contacto_correo"));
        if (b.containsKey("contacto_telefono")) identidad.putIfAbsent("telefono", b.get("contacto_telefono"));
        db.usuarioEditar(u.id(), CuentaController.datosIdentidad(identidad));
        String whatsapp = txt(b.get("contacto_whatsapp"));
        if (whatsapp.length() > 150) throw new Fallo(400, "Dato de WhatsApp demasiado largo");
        db.profesionalEditar(u.proId(), perfil, llenos == 4 ? ubicacion : null);
        if (b.containsKey("contacto_whatsapp")) db.profesionalWhatsapp(u.proId(), whatsapp);
        return db.profesionalPropio(u.proId());
    }

    @GetMapping("/profesionales/{id}")
    public Object detalle(@PathVariable("id") long id) {
        return encontrado(db.profesionalPublico(id), "Profesional no encontrado");
    }

    @GetMapping("/servicios/mios")
    @Acceso("profesional")
    public Object misServicios(@RequestAttribute("cuenta") Sesiones.Usuario u) {
        var servicios = db.servicioPorProfesional(u.proId());
        for (var servicio : servicios) servicio.put("album", fotos.album(servicio.get("id")));
        return servicios;
    }

    @PostMapping(value="/servicios", consumes="multipart/form-data")
    @Acceso("profesional")
    public Object crearServicio(@RequestAttribute("cuenta") Sesiones.Usuario u,
            @RequestParam String datos, @RequestParam(required=false) MultipartFile portada,
            @RequestParam(required=false) List<MultipartFile> nuevas) throws java.io.IOException {
        return creado(fotos.guardarServicio(u.proId(), null, formularioServicio(datos),
            Fotos.preparar(portada, null, nuevas)));
    }

    @PutMapping(value="/servicios/{id}", consumes="multipart/form-data")
    @Acceso("profesional")
    public Object editarServicio(@RequestAttribute("cuenta") Sesiones.Usuario u, @PathVariable long id,
            @RequestParam String datos, @RequestParam(required=false) MultipartFile portada,
            @RequestParam(required=false) List<String> conservar,
            @RequestParam(required=false) List<MultipartFile> nuevas) throws java.io.IOException {
        return fotos.guardarServicio(u.proId(), id, formularioServicio(datos), Fotos.preparar(portada, conservar, nuevas));
    }

    @PutMapping(value="/servicios/{id}", consumes="application/json")
    @Acceso("profesional")
    public Object cambiarEstadoServicio(@RequestAttribute("cuenta") Sesiones.Usuario u, @PathVariable long id,
            @RequestBody Map<String, Object> cuerpo) {
        if (!(cuerpo.get("activo") instanceof Boolean activo) || cuerpo.size() != 1) {
            throw new Fallo(400, "Abre el editor para modificar los datos del servicio");
        }
        return encontrado(db.servicioEditar(id, u.proId(), Map.of("estado", activo ? "activo" : "inactivo")),
            "Servicio no encontrado");
    }

    private Map<String, Object> formularioServicio(String datos) {
        try {
            var cuerpo = json.readValue(datos, new TypeReference<Map<String, Object>>() {});
            if (cuerpo == null) throw new Fallo(400, "Completa los datos del servicio");
            exigir(cuerpo, "nombre", "descripcion", "precio", "duracion", "categoria_id");
            return datosServicio(cuerpo);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new Fallo(400, "Datos del servicio inválidos");
        }
    }

    @GetMapping("/disponibilidad/mia")
    @Acceso("profesional")
    public Object miDisponibilidad(@RequestAttribute("cuenta") Sesiones.Usuario u) {
        return db.disponibilidadProfesionalPorProfesional(u.proId());
    }

    @PutMapping("/disponibilidad")
    @Acceso("profesional")
    public Object guardarHorarios(@RequestAttribute("cuenta") Sesiones.Usuario u, @RequestBody Map<String, Object> b) {
        exigir(b, "horarios");
        if (!(b.get("horarios") instanceof List<?> lista)) throw new Fallo(400, "Formato de horarios inválido");
        var horarios = new ArrayList<Map<String, Object>>();
        var vistos = new HashSet<Map<String, Object>>();
        for (Object horario : lista) {
            if (!(horario instanceof Map<?, ?> fila)) throw new Fallo(400, "Formato de horario inválido");
            long dia = entero(fila.get("dia"), 1, 7, "Día inválido");
            String desde = hora(fila.get("desde"));
            String hasta = "24:00".equals(txt(fila.get("hasta"))) ? "24:00" : hora(fila.get("hasta"));
            if (desde.compareTo(hasta) >= 0) throw new Fallo(400, "La hora de inicio debe ser anterior a la de fin");
            var dato = Map.<String, Object>of("dia", dia, "desde", desde, "hasta", hasta);
            if (!vistos.add(dato)) throw new Fallo(400, "Hay horarios repetidos");
            horarios.add(dato);
        }
        db.disponibilidadProfesionalReemplazar(u.proId(), horarios);
        return db.disponibilidadProfesionalPorProfesional(u.proId());
    }

    private Map<String, Object> datosServicio(Map<String, Object> b) {
        var datos = new LinkedHashMap<String, Object>();
        for (String campo : List.of("nombre", "descripcion")) {
            if (!b.containsKey(campo)) continue;
            String texto = txt(b.get(campo));
            if (texto.isEmpty() || (campo.equals("nombre") && texto.length() > 150)) throw new Fallo(400, "Campo inválido: " + campo);
            datos.put(campo, texto);
        }
        if (b.containsKey("precio")) {
            try {
                var precio = new BigDecimal(txt(b.get("precio")));
                if (precio.signum() < 0) throw new NumberFormatException();
                datos.put("precio", precio);
            } catch (NumberFormatException e) {
                throw new Fallo(400, "El precio debe ser un número mayor o igual a 0");
            }
        }
        if (b.containsKey("duracion") && !txt(b.get("duracion")).isEmpty()) {
            datos.put("duracion", entero(b.get("duracion"), 30, 1440, "La duración debe ser de 30 minutos a 24 horas"));
        }
        if (b.containsKey("categoria_id")) {
            long categoria = id(b.get("categoria_id"));
            if (db.categoriaServicioActivaPorId(categoria) == null) throw new Fallo(400, "La categoría no existe o está inactiva");
            datos.put("categoria_id", categoria);
        }
        if (b.containsKey("activo")) datos.put("estado", Boolean.TRUE.equals(b.get("activo")) ? "activo" : "inactivo");
        return datos;
    }
}
