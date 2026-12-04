package pe.conectaya;

class Fallo extends RuntimeException {
    final int codigo;

    Fallo(int codigo, String mensaje) {
        super(mensaje);
        this.codigo = codigo;
    }
}
