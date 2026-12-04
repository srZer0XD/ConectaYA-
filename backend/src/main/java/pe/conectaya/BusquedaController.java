package pe.conectaya;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import static pe.conectaya.Datos.*;

@RestController
@RequestMapping("/api")
class BusquedaController {
    private final Consultas db;

    private final Fotos fotos;

    BusquedaController(Consultas db, Fotos fotos) {
        this.fotos = fotos;
        this.db = db;
    }

    @GetMapping("/profesionales/{id}/servicios")
    public Object serviciosDeProfesional(@PathVariable("id") long id) {
        return db.servicioPublicos(id);
    }

    @GetMapping("/servicios/{id}")
    public Object detalleServicio(@PathVariable("id") long id) {
        var servicio = encontrado(db.servicioDetalle(id), "El servicio no existe o ya no está disponible");
        servicio.put("album", fotos.album(id));
        return servicio;
    }

    @GetMapping("/busqueda/servicios")
    public Object buscarServicios(@RequestParam Map<String, String> filtros) {
        return db.servicioBuscar(filtros);
    }

    @GetMapping("/busqueda/sugerencias")
    public Object sugerencias(@RequestParam Map<String, String> filtros) {
        String texto = txt(filtros.get("q"));
        return texto.length() < 2 ? List.of() : nombres(db.servicioSugerencias(texto));
    }

    @GetMapping("/busqueda/ciudades")
    public Object ciudades() {
        return nombres(db.servicioCiudades());
    }

    private List<Object> nombres(List<Map<String, Object>> filas) {
        return filas.stream().map(fila -> fila.get("nombre")).toList();
    }
}
