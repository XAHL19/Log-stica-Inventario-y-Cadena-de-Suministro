package co.edu.unipacifico.logistica.usuarios.excepcion;

/** La cuenta está bloqueada temporalmente por demasiados intentos fallidos. Se responde con HTTP 423. */
public class CuentaBloqueadaException extends RuntimeException {

    private final long minutosRestantes;

    public CuentaBloqueadaException(long minutosRestantes) {
        super("La cuenta está bloqueada temporalmente por varios intentos fallidos. Intente de nuevo en "
                + minutosRestantes + (minutosRestantes == 1 ? " minuto." : " minutos."));
        this.minutosRestantes = minutosRestantes;
    }

    public long getMinutosRestantes() {
        return minutosRestantes;
    }
}
