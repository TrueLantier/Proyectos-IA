from funcion import Funcion


class Reserva:
    def __init__(self, codigo: str, funcion: Funcion,
                 cliente: str, asientos: list[str]) -> None:
        self._codigo = codigo
        self._funcion = funcion
        self._cliente = cliente
        # tuple = inmutabilidad real (unmodifiableList no la garantiza)
        self._asientos = tuple(asientos)

    @property
    def total(self) -> int:
        return self._funcion.precio * len(self._asientos)

    @property
    def codigo(self) -> str: return self._codigo

    @property
    def funcion(self) -> Funcion: return self._funcion

    @property
    def cliente(self) -> str: return self._cliente

    @property
    def asientos(self) -> tuple[str, ...]: return self._asientos

    def __str__(self) -> str:
        asientos = "[" + ", ".join(self._asientos) + "]"
        return (f"{self._codigo} | {self._cliente} | "
                f"{self._funcion.pelicula.titulo} {self._funcion.horario} | "
                f"asientos {asientos} | total ${self.total}")