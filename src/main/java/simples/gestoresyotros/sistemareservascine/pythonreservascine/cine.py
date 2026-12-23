from clasificacion import Clasificacion
from funcion import Funcion
from pelicula import Pelicula
from reserva import Reserva
from reservaexception import ReservaException


class Cine:
    def __init__(self) -> None:
        self._funciones: list[Funcion] = []
        self._reservas: dict[str, Reserva] = {}   # dict conserva orden de inserción
        self._siguiente_id_funcion = 1
        self._siguiente_numero_reserva = 1

    def crear_funcion(self, pelicula: Pelicula, horario: str,
                      filas: int, columnas: int, precio: int) -> Funcion:
        f = Funcion(self._siguiente_id_funcion, pelicula, horario, filas, columnas, precio)
        self._siguiente_id_funcion += 1
        self._funciones.append(f)
        return f

    @property
    def funciones(self) -> tuple[Funcion, ...]:
        return tuple(self._funciones)             # ≈ unmodifiableList

    def buscar_funcion(self, id_funcion: int) -> Funcion:
        for f in self._funciones:
            if f.id == id_funcion:
                return f
        raise ReservaException(f"No existe la funcion {id_funcion}")

    def reservar(self, id_funcion: int, cliente: str,
                 codigos: list[str]) -> Reserva:
        if not cliente or not cliente.strip():
            raise ReservaException("El nombre del cliente es obligatorio.")
        if not codigos:
            raise ReservaException("Debes elegir al menos un asiento.")

        funcion = self.buscar_funcion(id_funcion)

        # FASE 1: validar TODO (LinkedHashSet ⇒ dict.fromkeys / dict)
        pedidos: dict[str, None] = {}
        for crudo in codigos:
            codigo = Funcion.normalizar(crudo)
            if not funcion.asiento_valido(codigo):
                raise ReservaException(f"Asiento inexistente: '{codigo}'")
            if funcion.esta_ocupado(codigo):
                raise ReservaException(f"Asiento ya ocupado: {codigo}")
            if codigo in pedidos:
                raise ReservaException(f"Asiento repetido en el pedido: {codigo}")
            pedidos[codigo] = None

        # FASE 2: mutar sólo cuando todo es válido
        for codigo in pedidos:
            funcion._ocupar(codigo)

        codigo_reserva = f"R-{self._siguiente_numero_reserva:04d}"
        self._siguiente_numero_reserva += 1
        reserva = Reserva(codigo_reserva, funcion, cliente.strip(), list(pedidos))
        self._reservas[codigo_reserva] = reserva
        return reserva

    def cancelar(self, codigo_reserva: str) -> Reserva:
        reserva = self._reservas.pop(codigo_reserva.strip().upper(), None)
        if reserva is None:
            raise ReservaException(f"No existe la reserva {codigo_reserva}")
        for asiento in reserva.asientos:
            reserva.funcion._liberar(asiento)
        return reserva

    def reservas_de(self, cliente: str) -> list[Reserva]:
        nombre = cliente.strip().casefold()
        return [r for r in self._reservas.values()
                if r.cliente.casefold() == nombre]