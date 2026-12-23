from pelicula import Pelicula


class Funcion:
    def __init__(self, id: int, pelicula: Pelicula, horario: str,
                 filas: int, columnas: int, precio: int) -> None:
        self._id = id
        self._pelicula = pelicula
        self._horario = horario
        self._filas = filas
        self._columnas = columnas
        self._precio = precio
        self._ocupados: set[str] = set()

    @staticmethod
    def normalizar(codigo: str | None) -> str:
        return "" if codigo is None else codigo.strip().upper()

    def asiento_valido(self, codigo: str) -> bool:
        if len(codigo) < 2:
            return False
        fila = codigo[0]
        if fila < "A" or fila >= chr(ord("A") + self._filas):
            return False
        try:
            numero = int(codigo[1:])
        except ValueError:
            return False
        return 1 <= numero <= self._columnas

    def esta_ocupado(self, codigo: str) -> bool:
        return codigo in self._ocupados

    # "_" = “package-private”: convención, no hay enforcement real en Python.
    def _ocupar(self, codigo: str) -> None:
        self._ocupados.add(codigo)

    def _liberar(self, codigo: str) -> None:
        self._ocupados.discard(codigo)

    def mapa_de_sala(self) -> str:
        lineas = ["     " + "".join(f"{c:3d}" for c in range(1, self._columnas + 1))]
        for f in range(self._filas):
            letra = chr(ord("A") + f)
            fila = f"  {letra}  " + "".join(
                "  X" if f"{letra}{c}" in self._ocupados else "  ."
                for c in range(1, self._columnas + 1)
            )
            lineas.append(fila)
        return "\n".join(lineas) + "\n"

    # Getters como properties (lectura natural: f.id, f.precio, ...)
    @property
    def id(self) -> int: return self._id

    @property
    def precio(self) -> int: return self._precio

    @property
    def pelicula(self) -> Pelicula: return self._pelicula

    @property
    def horario(self) -> str: return self._horario

    def __str__(self) -> str:
        return f"[{self._id}] {self._pelicula} - {self._horario} - ${self._precio}"