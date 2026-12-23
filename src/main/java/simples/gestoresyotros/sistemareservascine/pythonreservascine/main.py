from cine import Cine
from clasificacion import Clasificacion
from pelicula import Pelicula
from reserva_exception import ReservaException


def leer_entero(mensaje: str) -> int:
    while True:
        try:
            return int(input(mensaje).strip())
        except ValueError:
            print("Escribe un numero entero.")


def precargar_datos(cine: Cine) -> None:
    cine.crear_funcion(
        Pelicula("Interestelar", 169, Clasificacion.MAYORES_12), "18:30", 5, 8, 10)
    cine.crear_funcion(
        Pelicula("Coco", 105, Clasificacion.TODOS), "16:00", 4, 6, 7)


def listar_funciones(cine: Cine) -> None:
    for f in cine.funciones:
        print(f)


def ver_sala(cine: Cine) -> None:
    id_f = leer_entero("ID de funcion: ")
    print(cine.buscar_funcion(id_f).mapa_de_sala())


def reservar(cine: Cine) -> None:
    listar_funciones(cine)
    id_f = leer_entero("ID de funcion: ")
    print(cine.buscar_funcion(id_f).mapa_de_sala())
    cliente = input("Nombre del cliente: ")
    codigos = input("Asientos (ej: A1,A2,B3): ").split(",")
    r = cine.reservar(id_f, cliente, codigos)
    print(f"Reserva creada: {r}")


def cancelar(cine: Cine) -> None:
    r = cine.cancelar(input("Codigo de reserva: "))
    print(f"Cancelada: {r}")


def mis_reservas(cine: Cine) -> None:
    lista = cine.reservas_de(input("Nombre del cliente: "))
    if not lista:
        print("Sin reservas.")
    for r in lista:
        print(r)


def mostrar_menu() -> None:
    print("\n=== CINE ===")
    print("1. Ver funciones")
    print("2. Ver sala")
    print("3. Reservar")
    print("4. Cancelar reserva")
    print("5. Mis reservas")
    print("0. Salir")


def main() -> None:
    cine = Cine()
    precargar_datos(cine)
    opcion = -1
    while opcion != 0:
        mostrar_menu()
        opcion = leer_entero("Opcion: ")
        try:
            if   opcion == 1: listar_funciones(cine)
            elif opcion == 2: ver_sala(cine)
            elif opcion == 3: reservar(cine)
            elif opcion == 4: cancelar(cine)
            elif opcion == 5: mis_reservas(cine)
            elif opcion == 0: print("Hasta luego.")
            else: print("Opcion invalida.")
        except ReservaException as e:
            print(f"[!] {e}")


if __name__ == "__main__":
    main()