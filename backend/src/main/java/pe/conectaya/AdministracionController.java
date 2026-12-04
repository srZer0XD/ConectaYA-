package pe.conectaya;

import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import org.springframework.web.bind.annotation.*;
import static pe.conectaya.Datos.*;

@RestController
@RequestMapping("/api")
class AdministracionController {
    private final Consultas db;
    private final Notificaciones notificaciones;

    AdministracionController(Consultas db, Notificaciones notificaciones) {
        this.db = db;
        this.notificaciones = notificaciones;
    }

    @GetMapping("/admin/documentos")
    @Acceso("administrador")
    public Object documentos() {
        return db.documentoProfesionalTodos();
    }

    @PutMapping("/admin/documentos/{id}")
    @Acceso("administrador")
    public Object validarDocumento(@PathVariable("id") long id, @RequestBody Map<String, Object> b) {
        exigir(b, "estado");
        String estado = txt(b.get("estado"));
        if (!List.of("aprobado", "rechazado").contains(estado)) throw new Fallo(400, "Estado inválido");
        var doc = encontrado(db.documentoProfesionalValidar(id, estado), "Documento no encontrado");
        notificaciones.generar(doc.get("usuario_id"), "Tu documento \"" + doc.get("tipo") + "\" fue " + estado + ".");
        if ("aprobado".equals(estado)) {
            var p = db.profesionalVerificarSiCompleto(doc.get("profesional_id"));
            if (p != null) notificaciones.generar(p.get("usuario_id"), VERIFICADO);
        }
        return doc;
    }

    @GetMapping("/admin/usuarios")
    @Acceso("administrador")
    public Object usuarios() {
        return db.usuarioListar();
    }

    @PutMapping("/admin/usuarios/{id}/estado")
    @Acceso("administrador")
    public Object gestionarUsuario(@RequestAttribute("cuenta") Sesiones.Usuario u, @PathVariable("id") long id, @RequestBody Map<String, Object> b) {
        exigir(b, "estado");
        String estado = txt(b.get("estado"));
        if (!List.of("activo", "bloqueado").contains(estado)) throw new Fallo(400, "Estado inválido");
        if (u.id() == id) throw new Fallo(400, "No puedes cambiar el estado de tu propia cuenta");
        return encontrado(db.usuarioCambiarEstado(id, estado), "Usuario no encontrado");
    }

    @PutMapping("/admin/profesionales/{id}/verificar")
    @Acceso("administrador")
    public Object verificarProfesional(@PathVariable("id") long id) {
        var p = encontrado(db.profesionalVerificar(id), "Profesional no encontrado");
        notificaciones.generar(p.get("usuario_id"), VERIFICADO);
        return p;
    }

    @GetMapping("/categorias")
    public Object categoriasActivas() {
        return db.categoriaServicioActivas();
    }

    @GetMapping("/categorias/todas")
    @Acceso("administrador")
    public Object categoriasTodas() {
        return db.categoriaServicioTodas();
    }

    @PostMapping("/categorias")
    @Acceso("administrador")
    public Object crearCategoria(@RequestBody Map<String, Object> b) {
        exigir(b, "nombre");
        String descripcion = txt(b.get("descripcion"));
        return creado(db.categoriaServicioCrear(nombreCategoria(b.get("nombre")), descripcion.isEmpty() ? null : descripcion));
    }

    @PutMapping("/categorias/{id}")
    @Acceso("administrador")
    public Object editarCategoria(@PathVariable("id") long id, @RequestBody Map<String, Object> b) {
        var cambios = new LinkedHashMap<String, Object>();
        if (b.containsKey("nombre")) cambios.put("nombre", nombreCategoria(b.get("nombre")));
        if (b.containsKey("descripcion")) cambios.put("descripcion", txt(b.get("descripcion")));
        if (b.containsKey("activa")) cambios.put("activa", Boolean.TRUE.equals(b.get("activa")));
        return encontrado(db.categoriaServicioEditar(id, cambios), "Categoría no encontrada");
    }

    private static final String VERIFICADO = "Tu perfil fue verificado. Ya tienes la insignia de profesional verificado.";

    private String nombreCategoria(Object nombre) {
        String texto = txt(nombre);
        if (texto.isEmpty() || texto.length() > 100) throw new Fallo(400, "El nombre es obligatorio (máximo 100 caracteres)");
        return texto;
    }
}
