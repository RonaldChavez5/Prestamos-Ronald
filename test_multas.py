from datetime import date, timedelta
import pytest
from domain import CalculadoraMulta


@pytest.mark.parametrize("dias,monitor,esperado", [
    (-1, False, 0), (0, False, 0), (1, False, 2000),
    (25, False, 50000), (40, False, 50000),
    (3, True, 3000), (40, True, 25000), (0, True, 0),
], ids=["antes_del_limite", "dia_limite", "un_dia_retraso", "justo_tope",
        "supera_tope", "monitor_tres_dias", "monitor_con_tope", "monitor_sin_multa"])
def test_calcular_multa(dias, monitor, esperado):
    calculadora = CalculadoraMulta()
    limite = date(2026, 11, 25)

    resultado = calculadora.calcular(limite, limite + timedelta(days=dias), monitor)

    assert resultado == esperado
