from datetime import date

MULTA_POR_DIA = 2_000
MULTA_MAXIMA = 60_000


class CalculadoraMulta:
    def calcular(self, fecha_limite: date, fecha_devolucion: date,
                 es_monitor: bool = False) -> int:
        dias = max(0, (fecha_devolucion - fecha_limite).days)
        multa = min(dias * MULTA_POR_DIA, MULTA_MAXIMA)
        return multa // 2 if es_monitor else multa

    def describir_tarifa(self) -> str:
        return f"Tarifa diaria: {MULTA_POR_DIA} COP; tope: {MULTA_MAXIMA} COP"
