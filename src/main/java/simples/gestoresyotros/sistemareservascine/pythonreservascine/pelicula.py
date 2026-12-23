from dataclasses import dataclass

from clasificacion import Clasificacion


@dataclass(frozen=True)               # ≈ final en todos los campos
class Pelicula:
    titulo: str
    duracion_min: int
    clasificacion: Clasificacion

    def __str__(self) -> str:         # ≈ toString()
        return f"{self.titulo} ({self.duracion_min} min, {self.clasificacion.name})"