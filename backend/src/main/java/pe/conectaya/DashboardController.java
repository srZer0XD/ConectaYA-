package pe.conectaya;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import static pe.conectaya.Datos.*;

@RestController
@RequestMapping("/api")
class DashboardController {
    private final Consultas db;

    DashboardController(Consultas db) {
        this.db = db;
    }

    @GetMapping("/dashboard/cliente")
    @Acceso("cliente")
    public Object resumenCliente(@RequestAttribute("cuenta") Sesiones.Usuario u) {
        return db.resumenCliente(u.id());
    }

    @GetMapping("/dashboard/profesional")
    @Acceso("profesional")
    public Object resumenProfesional(@RequestAttribute("cuenta") Sesiones.Usuario u) {
        return db.resumenProfesional(u.proId());
    }

    @GetMapping("/dashboard/admin")
    @Acceso("administrador")
    public Object resumenAdmin() {
        return db.resumenAdmin();
    }
}
