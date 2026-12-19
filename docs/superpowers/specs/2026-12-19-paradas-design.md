# Bloque 2: paradas — diseño

Aprobado por Jaime (19/12/2026). Rama `feature/paradas`, desde `master`.

**Para qué:** en una salida larga (comida, gasolinera) la app sigue guardando un punto cada 2 s sin moverse. Eso son miles de puntos inútiles, una subida más lenta y una duración que no dice cuánto se ha rodado.

## Cómo funciona

- **Cuándo es parada:** 2 min sin llegar a 10 km/h. Un semáforo no cuenta.
- **Durante la parada:** un punto cada 60 s en vez de cada 2 s. La ruta sigue abierta.
- **Cuándo se sigue:** al mantener 10 km/h durante 2 s (para que un salto suelto del GPS no la reanude). Vuelve sola a un punto cada 2 s.
- **Tiempo en marcha:** se descuenta la parada entera, también los 2 min que se tarda en detectarla. Por eso el cronómetro baja 2 min al entrar en pausa y se queda quieto.
- **ESP32 sin corriente:** 2 min sin datos del dispositivo cuentan como parada. Al dar el contacto reconecta solo y la ruta sigue. En la parada se busca con descansos de 30 s (ahora 3 s) para gastar menos batería; puede tardar hasta medio minuto más en seguir.
- **Móvil sin señal GPS:** en un túnel no se sabe la velocidad, así que no cuenta como parada hasta los 10 min (garaje).

## Qué se ve

- **Telemetría:** la tarjeta de arriba pasa a "Ruta en pausa: estás parado. Seguirá sola al arrancar." y debajo "No cierres la app ni apagues la ubicación" (con el ESP32, "ni apagues el Bluetooth").
- **Notificación:** título "Ruta en pausa" con el mismo aviso y sin cronómetro corriendo.
- **Detalle de ruta (app y web) y diálogo de guardar:** la duración principal es el tiempo en marcha; debajo, en pequeño, "Total 3 h 10 min" solo si hubo paradas. Historial, perfil, motos y velocidad media usan el tiempo en marcha.

## Cómo se hace

- **App:** clase nueva `DetectorParadas`, sin nada de Android, que recibe hora, velocidad y si hay señal y dice si está parado y cuánto tiempo lleva. `GrabacionRuta` la usa para el ritmo de puntos y el tiempo, y guarda su estado en disco. Una comprobación periódica cubre el caso de no recibir datos. Si la app se cierra en una parada, la ruta se puede reanudar hasta 6 h después (fuera de ella siguen siendo 30 min).
- **Servidor:** columna nueva y opcional `ruta.duracion_total_segundos`; las rutas antiguas y las de la `v1.4` la dejan vacía y se ven como ahora. Al ser una columna y no una tabla, no hay que tocar el RLS.
- **Puntos por lotes:** ahora se inserta cada punto con su propio viaje a la base de datos. Se pasa a insertarlos en grupos con `JdbcTemplate`, en la misma transacción que la ruta: o se guarda todo o nada.

## Alternativas

- **Parar la ruta del todo y que el usuario la reanude:** más simple, pero si se le olvida pierde la vuelta.
- **No guardar ningún punto parado:** ahorra algo más, pero no se distingue una parada de un fallo.
- **Recortar los puntos al final, en el servidor:** no reduce lo que se sube, que es el problema.

## Pruebas

- Tests de `DetectorParadas`: semáforo, parada, reanudar, salto suelto del GPS, sin datos, túnel y garaje, y recuperar la ruta en plena parada.
- Tests del servidor: duración total opcional y que todos los puntos se guardan en orden y a medias ninguno.
- En el Xiaomi: quieto 2 min con el móvil y con el ESP32, quitarle la corriente y devolvérsela. La reanudación por velocidad solo se puede ver en moto.

## Fuera

Contar o listar las paradas, marcarlas en el mapa y que el usuario elija los tiempos.
