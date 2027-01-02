# Qué funciona y qué falta para terminar Epson RA Simulator

Estado explicado al 2 de enero de 2027, UTC−6. Este documento acompaña a [KNOWN-REMAINING](KNOWN-REMAINING.md), conserva sus identificadores 1–29 y explica qué significa cada pendiente para quien programa desde RC+. El [HANDOFF](../HANDOFF.md) contiene el último resultado operativo y prevalece si aparece una aceptación posterior.

**Ya se puede compilar y ejecutar un subconjunto de SPEL desde RC+ de Windows en Android por USB.** Hay movimiento articular y lineal, herramientas/TCP, puntos, Local, condiciones, bucles, variables y arreglos numéricos, E/S y una pinza de dos dedos en la celda existente. Se han realizado pruebas reales de edición de puntos, ejecución, interrupción y recuperación; no son sólo pruebas de conexión. Eso todavía no equivale a ejecutar cualquier programa de Epson ni a tener todas las ventanas, objetos y opciones de su simulador.

La prioridad actual es resolver las trabas con **RC+ visible** y la memoria retenida. La reducción de CPU al minimizar fue una mitigación, no el cierre del problema. La investigación está activa; este documento no anticipa su resultado.

Para llegar a un simulador útil no hace falta tratar todos los pendientes como si bloquearan lo mismo:

| Necesidad | Bloques que la atienden | Resultado que debe poder observar el usuario |
|---|---|---|
| Programar y ejecutar de forma confiable desde la computadora | 25, 16, 24, 6, 26 y 28 | RC+ responde, los estados del controlador son coherentes y las tareas se pueden compilar, detener y volver a iniciar sin perder trabajo. |
| Hacer tareas generales, por ejemplo acomodar piezas en una bodega | 2–5, 7, 9–11 y 22, según las instrucciones y objetos de la tarea | El programa usa instrucciones compatibles, mueve la herramienta correcta, toma objetos reales de la escena y verifica sus sensores y destino. |
| Completar Android como aplicación de trabajo independiente | 12–15, 23 y 27 | Sus editores y controles funcionan, los proyectos se guardan y exportan, y se pueden recuperar datos antiguos sin mezclarlos. |
| Ampliar compatibilidad y preparar distribución | 8, 17–20 y las pruebas correspondientes | Se declaran claramente dispositivos, formatos, opciones y funciones admitidos, y la versión puede entregarse con sus recursos y documentación. |

Son prioridades de uso, no una exclusión del plan original. **Los bloques 1, 21 y 29 están cerrados dentro de su alcance probado; los otros 26 tienen trabajo pendiente.** El 1 describe la función de puntos y el 21 su aceptación en hardware: no son dos funciones distintas. Los bloques tampoco tienen el mismo tamaño, por lo que dividir los cerrados entre 29 no produce un porcentaje honesto de todo el proyecto.

## 1. Puntos parciales y editor de RC+ — cerrado con alcance probado

**Ya funciona:** definir sólo ciertas coordenadas, editar puntos desde RC+ y sincronizarlos con Android. Se guardó P299.X=91 desde el editor; Android conservó el mismo archivo y ejecutó rutas que usaron ese valor.

**Qué falta aquí:** nada para repetir esa aceptación concreta. Las otras operaciones de puntos se encuentran en el 2 y el cambio entre proyectos en el 28.

**Qué significa para ti:** puedes corregir un punto desde la computadora sin volver a escribir toda la pose. **Cierre comprobado:** edición, comparación de archivos y movimiento/E/S reales; se conserva como regresión si cambia el editor. [Evidencia](superpowers/reports/2026-12-31-partial-points-editor-acceptance.md).

## 2. Operaciones de puntos y marcos que aún no están completas

**Ya funciona:** Here, acceso y aritmética de puntos dentro del subconjunto entregado, etiquetas, SavePoints, importación .pts, conversión @Local, calibración y configuraciones de brazo/codo/muñeca ampliadas.

**Falta:** ExportPoints, conservar descripciones al guardar, persistir toda la configuración Local/AutoLJM y completar operaciones y consultas aún rechazadas. También hay diferencias que verificar en selectores, rangos y configuraciones ambiguas.

**Consecuencia:** una ruta con los puntos soportados puede funcionar; una función de exportación o configuración adicional puede fallar aunque parezca relacionada.

**Para cerrarlo:** implementar cada operación declarada, comparar sus resultados con la referencia nativa y probar edición→guardado→reapertura→movimiento desde RC+ en Android. Los ejes adicionales sólo aplican cuando exista su modelo. [Límites de Local](superpowers/reports/2026-12-30-local-admin-acceptance.md#explicit-limits), [guardado](superpowers/reports/2026-12-30-saved-points-acceptance.md).

## 3. Variables, tipos y funciones SPEL generales

**Ya funciona:** variables numéricas/Double, arreglos numéricos, Redim/Preserve/UBound y llamadas escalares dentro de límites definidos. También existen cadenas locales ASCII de hasta 255 caracteres.

**Falta:** globals de módulo más amplios, tipos fuente adicionales, ByRef, recursión y llamadas generales, argumentos al inicio nativo y cadenas en arreglos, parámetros, retornos y Preserve.

**Consecuencia:** un programa organizado en módulos o que modifica datos por referencia puede no ejecutarse todavía; eso no significa que todos los bucles o arreglos existentes falten.

**Para cerrarlo:** aceptar y ejecutar cada forma soportada, verificar alcance y vida de las variables, y probar desde RC+ una tarea modular que procese varias piezas, con resultados y errores reproducibles. [Funciones actuales](superpowers/reports/2026-12-24-runtime-functions.md).

## 4. Instrucciones, comunicaciones y diagnóstico de programas

**Ya funciona:** condiciones If/ElseIf, For, Do y llamadas admitidas; Android muestra un mensaje acotado cuando la compilación o ejecución falla.

**Falta:** otras formas de control de flujo, Wait y direcciones de E/S calculadas, Print general, manejo de errores, multitarea más amplia, archivos y comunicaciones serie/red documentadas, como OpenCom/ReadBin/ChkCom. Los errores necesitan identificar archivo, función y línea con precisión.

**Consecuencia:** un ciclo que espera instrucciones de una ESP32 o ejecuta varias tareas puede necesitar funciones aún ausentes. El rechazo debe ser explícito, nunca simular que una orden desconocida se ejecutó.

**Para cerrarlo:** entregar una matriz de instrucciones admitidas y probar cada extensión con programas positivos y negativos desde RC+ en Android. [Compilador](../app/src/main/java/mx/youteachtk/epsonrasimulator/epson/protocol/EpsonRuntimeSourceCompiler.kt), [diagnóstico actual](superpowers/reports/2026-12-30-general-runtime.md#program-diagnostics-increment).

## 5. Entradas y salidas nativas adicionales

**Ya funciona:** E/S del subconjunto utilizado por los programas, lecturas nativas de bits/bytes/palabras y el inventario del monitor de RC+. La tarea reciente terminó mostrando 63/4/91 en sus bytes de salida.

**Falta:** formas nativas de escritura y edición por bloques todavía rechazadas, con comprobación de rangos, atomicidad y reglas de propiedad de sensores/pinza. Fieldbus es una ampliación distinta.

**Consecuencia:** leer el monitor no demuestra que todas sus formas de editar salidas funcionen. Tampoco debe permitirse sobrescribir un sensor calculado como si fuera una salida libre.

**Para cerrarlo:** escribir desde la interfaz nativa, observar el efecto en Android y comprobar que una solicitud inválida no cambie parcialmente el bloque ni deje la pinza en un estado incoherente. [Contrato de E/S](../app/src/main/java/mx/youteachtk/epsonrasimulator/epson/protocol/EpsonIoProtocol.kt).

## 6. Motor, potencia, Reset, Home y estado del controlador

**Ya existe:** un modelo de estados del accionamiento y una parte de las respuestas/configuración del controlador.

**Falta:** conectar ese modelo a SharedRuntime, al protocolo y a las pantallas: Motor On/Off, cancelación y frenos conceptuales, Power Low/High con límites efectivos, Reset/Home y modos de control.

**Consecuencia:** para comportarse como un robot, no basta con recibir una orden: apagar motores debe impedir movimiento, y cambiar potencia debe afectar los límites que usa el planificador.

**Para cerrarlo:** una tarea y una secuencia de acciones nativas deben demostrar los estados permitidos/prohibidos, su efecto sobre el movimiento y la recuperación posterior. La existencia de la clase no cuenta como integración terminada. [Diseño e integración pendientes](superpowers/reports/2026-12-24-controller-drive-model.md).

## 7. Trayectorias avanzadas y tiempos de movimiento

**Ya funciona:** Go, Move lineal, ROT y los ajustes entregados de velocidad/aceleración; el factor previo al inicio también tiene aceptación nativa.

**Falta:** CP para enlazar segmentos, arcos, familias Jump/Arch, aceleración porcentual y dominios como pallet/ECP/ejes auxiliares cuando exista su modelo. Hay que mejorar o acotar discontinuidades del reloj entre segmentos y calibrar tiempos/límites por robot y carga.

**Consecuencia:** se pueden ejecutar rutas admitidas, pero aún no afirmar que su suavidad, duración o todas sus trayectorias equivalgan al robot de Epson.

**Para cerrarlo:** comparar geometría, continuidad, duración y límites con referencias definidas y ejecutar rutas distintas en Android, incluidas esquinas, arcos y pasos sobre obstáculos. [Temporización actual](superpowers/reports/2026-12-24-profiled-motion-timing.md).

## 8. Proyectos disponibles sólo como compilados

**Ya funciona:** la ruta de ejecución basada en fuente compatible. Conservar o transferir un archivo .obj no equivale a ejecutarlo.

**Falta:** determinar si hay una vía documentada y autorizada para interoperar con un proyecto sin fuente; si no existe, mantener ese formato fuera del alcance y rechazarlo claramente.

**Consecuencia:** necesitas la fuente compatible del proyecto para la ruta actual. No se debe prometer ejecución de cualquier binario que RC+ pueda enviar.

**Criterio de cierre:** una vía de interoperabilidad demostrada con un proyecto de prueba autorizado, o una decisión de alcance explícita y comprobada en la interfaz. No forma parte de este trabajo eludir protecciones. [Viabilidad registrada](superpowers/reports/2026-12-24-compiled-native-feasibility.md).

## 9. Escena general: piezas, bodega, pizarrón y objetos propios

**Ya funciona:** una celda de entrenamiento con piezas y pinza; no es todavía un editor general de cualquier escena.

**Falta:** crear/importar y editar objetos con nombre, tamaño y pose; compartir esos datos con el runtime y añadir SimGet/SimSet y Pick/Place explícitos. Mesas, fixtures, pallets y transportadores necesitan comportamiento, no sólo dibujo.

**Consecuencia:** agregar un pizarrón o las piezas de una bodega requiere que el simulador sepa dónde están, cómo se sujetan y cómo cambian de lugar. Mostrar una malla por sí solo no lo resuelve.

**Para cerrarlo:** importar o crear varios objetos, guardarlos, consultarlos desde el programa, tomarlos y colocarlos en destinos comprobados. Debe servir para tareas distintas, sin especializar el simulador en Emotions. [Diseño de objetos pendiente](superpowers/reports/2026-12-24-scene-rigid-box-design.md).

## 10. Física y colisiones de escenas generales

**Ya funciona:** autocolisión C4 entre eslabones no adyacentes y las guardias/objetos de la celda actual.

**Falta:** extender contacto, geometría de colisión y dinámica a objetos y mallas importados, piezas sujetas y transportadores. El volumen visible, el que se puede agarrar y el que colisiona deben coincidir.

**Consecuencia:** un objeto nuevo podría atravesar otro o bloquear una maniobra válida si sólo se añade su apariencia. Tampoco debe reaparecer el bloqueo permanente al sujetar una pieza.

**Para cerrarlo:** ensayar aproximación, agarre, traslado, contacto y retirada con objetos distintos; verificar tanto choques detectados como movimientos válidos, con tiempos de cálculo acotados. [Guardia existente](../app/src/main/java/mx/youteachtk/epsonrasimulator/runtime/motion/TrainingCollisionGuard.kt), [regresiones C4](../app/src/test/java/mx/youteachtk/epsonrasimulator/runtime/motion/RobotSelfCollisionTest.kt).

## 11. Herramientas personalizadas y procesos

**Ya funciona:** pinza de dos dedos y montaje sincronizado con la cinemática del robot.

**Falta:** editor/biblioteca de herramientas propias, ventosa, soldadura, mano articulada y sus sensores/órdenes. El servicio nativo Epson Hand tampoco está implementado.

**Consecuencia:** incorporar la pinza diseñada no consiste sólo en cargar su CAD: hacen falta montaje, TCP, geometría, apertura/cierre, sensores y reglas para sujetar objetos.

**Para cerrarlo:** montar una herramienta, definir su TCP, accionarla desde RC+, comprobar agarre/liberación y colisiones y conservarla al guardar la escena. Cada proceso nuevo necesita aceptación propia. [Catálogo y alcance](ACCESSORIES.md), [modelo actual](../app/src/main/java/mx/youteachtk/epsonrasimulator/runtime/tool/ToolRuntimeModels.kt).

## 12. RC+ Trainer dentro de Android

**Ya existe:** la estructura local de ventanas, páginas y parte de sus flujos. La ejecución desde RC+ de Windows ya usa el runtime Android.

**Falta:** conectar el editor de fuente local con compilación/ejecución; completar Command Window, gestión de archivos y proyectos, depuración y las páginas de configuración que siguen estructurales o deshabilitadas.

**Consecuencia:** una ventana parecida a RC+ en Android no significa que todas sus acciones funcionen. Este bloque permite trabajar también desde la tablet, además de usarla como simulador conectado a Windows.

**Para cerrarlo:** crear, editar, compilar, ejecutar y corregir una tarea desde Android; comprobar cada ventana declarada funcional y mantener claramente deshabilitado lo no implementado. [Run local](../app/src/main/java/mx/youteachtk/epsonrasimulator/ui/rcplus/run/RcRunWindow.kt), [catálogo](../app/src/main/java/mx/youteachtk/epsonrasimulator/ui/rcplus/RcPlusWorkspaceCatalog.kt).

## 13. Programación y manipulación completas en Visual Lab

**Ya funciona:** la escena y sus controles existentes; el runtime por protocolo resuelve poses más amplias que las expuestas por algunos controles táctiles.

**Falta:** representar el lenguaje ejecutable en el editor visual, conservar comentarios/Direct Code y sincronizar línea/tarea/depuración. Añadir edición táctil completa de orientación, anillos y juntas, selección de soluciones y avisos de singularidad/colisión.

**Consecuencia:** algunas poses se pueden programar desde Windows pero no construir aún con la misma comodidad desde la escena Android; el panel TCP todavía limita su objetivo a posición.

**Para cerrarlo:** crear una tarea con cambios de posición y orientación desde la interfaz visual, ejecutar exactamente esa tarea y volver al código sin perder información. [Panel actual](../app/src/main/java/mx/youteachtk/epsonrasimulator/ui/visual/tcp/TcpTargetPanel.kt), [interacción prevista](INTERACTION.md).

## 14. Idioma, ayuda y aprendizaje

**Ya existe:** contenido e interfaces en español/inglés, con textos aún escritos directamente en distintas pantallas.

**Falta:** un servicio de idioma compartido, traducción consistente de mensajes y ayuda contextual original, además de recorridos, retos y seguimiento del aprendizaje.

**Consecuencia:** cambiar de experiencia puede mostrar términos mezclados o dejar al usuario sin explicación de un control o error. Una demostración de movimiento no es un curso completo.

**Para cerrarlo:** cambiar de idioma sin perder contexto, revisar pantallas y errores de ambas experiencias y completar una lección que evalúe una tarea real. No bloquea por sí solo ejecutar desde Windows las funciones ya aceptadas. [Objetivo de localización](MASTER-PLAN.md#full-app-localization).

## 15. Guardar y recuperar el trabajo completo

**Ya se conserva:** ventanas, puntos, juntas, secuencias, configuración de celda y enclosure; el esquema de sesión actual es 8. SavePoints tiene aceptación de restauración.

**Falta:** persistir los objetos, herramientas propias, cámara y progreso educativo al entregar esos dominios; completar configuración del controlador, recuperación explícita de snapshots corruptos y conflictos al exportar.

**Consecuencia:** una bodega creada debe abrirse igual después, pero una tarea interrumpida no debe arrancar sola al recuperar el proyecto.

**Para cerrarlo:** guardar→cerrar/recrear→abrir y comparar escena/configuración; provocar un archivo dañado y un conflicto de destino sin perder el original. La aceptación de fallos del proveedor de archivos está separada en el 23. [Persistencia](PERSISTENCE.md), [snapshot actual](../app/src/main/java/mx/youteachtk/epsonrasimulator/project/persistence/session/ProjectSessionSnapshot.kt).

## 16. Fallos de ADB y autorización USB repetida

**Ya se corrigieron:** defectos concretos del exportador y del arranque/recuperación; existen sesiones USB y recuperaciones aceptadas. La transferencia rápida normal sigue siendo la vía preferida.

**Falta:** demostrar la causa de las solicitudes duplicadas de autorización y los fallos intermitentes de lectura/escritura, y verificar una corrección. Los registros no prueban por sí solos dos claves o dos servidores ADB competidores.

**Consecuencia:** una caída real de ADB todavía puede impedir instalar o reconectar, aunque el controlador simulado funcione cuando el enlace está disponible.

**Para cerrarlo:** capturar una recurrencia en Windows/ADB/Android, corregir su causa y repetir la operación afectada sin dobles avisos ni pérdida de estado. No hace falta imponer 30 minutos, revocar permisos repetidamente ni cambiar automáticamente a Bluetooth. [Diagnóstico de autorización](superpowers/reports/2026-12-31-usb-double-authorization-diagnosis.md).

## 17. Wi-Fi y métricas inalámbricas

**Ya funciona con alcance probado:** Bluetooth manual tuvo conexión, compilación, movimiento y reconexión en una combinación Android 13/radio. USB continúa como predeterminado.

**Falta:** el endpoint LAN en Android para Wi-Fi, sus permisos/control de acceso y medidas reales de señal/latencia. El relay de Windows por sí solo no completa esta conexión.

**Consecuencia:** no se puede ofrecer Wi-Fi como función terminada, ni mostrar una calidad inventada. Bluetooth no debe activarse solo cuando se pierde el cable.

**Para cerrarlo:** selección manual, conexión RC+→puente→Android, tarea real, desconexión y reconexión por Wi-Fi, con métricas medidas. Otras combinaciones Bluetooth requieren las pruebas del 24. [Estado inalámbrico](../tools/windows-usb/WIRELESS.md), [aceptación Bluetooth](superpowers/progress/2026-12-24-bluetooth-hardware.md).

## 18. Más robots, perfiles y opciones de Epson

**Ya existe:** un proveedor/perfil C4 y una arquitectura para ampliar capacidades.

**Falta:** verificar y declarar las opciones por perfil, validar un segundo robot y desarrollar los dominios adicionales que se ofrezcan: Vision, Force, conveyor tracking, fieldbus, ejes auxiliares, entre otros.

**Consecuencia:** que un menú o una arquitectura permita una opción no demuestra que esa opción esté simulada. Otros modelos o RC+ 8 no quedan certificados por las pruebas del C4 actual.

**Para cerrarlo:** publicar capacidades reales por perfil y demostrar cada robot/opción con su configuración, geometría, instrucciones y pruebas. Son ampliaciones de compatibilidad; el control de robots físicos permanece fuera del entorno autorizado de simulación. [Catálogo previsto](MASTER-PLAN.md#future-robot-and-simulator-catalog).

## 19. Preparar una versión distribuible

**Ya hay:** código, APK de trabajo y evidencia de pruebas para desarrollo.

**Falta:** cerrar empaquetado y aceptación de la versión y resolver la procedencia/sustitución o autorización comercial de recursos derivados de CAD antes de una entrega pública pagada.

**Consecuencia:** que funcione en esta instalación no lo convierte automáticamente en un producto listo para instalar y distribuir a otras personas.

**Para cerrarlo:** un paquete reproducible, instrucciones, alcance de soporte claro y recursos con situación documentada, más instalación y aceptación en un entorno limpio. Este punto registra requisitos existentes, no añade una evaluación legal nueva ni bloquea las pruebas locales autorizadas. [Estrategia de assets](robots/ASSET-REPLACEMENT-STRATEGY.md), [criterios de versión útil](MASTER-PLAN.md#definition-of-first-useful-release).

## 20. Documentación que refleje la realidad

**Ya se mantiene:** HANDOFF y un inventario de pendientes con evidencia reciente.

**Falta:** reconciliar encabezados antiguos de README, MASTER-PLAN, ROADMAP y documentos de controlador/pruebas/persistencia; distinguir implementado, probado en software y aceptado en Android.

**Consecuencia:** un texto histórico puede hacer parecer que falta algo ya entregado o que está terminado algo que sólo se diseñó. Eso también hace engañoso un porcentaje global.

**Para cerrarlo:** revisar cada capacidad contra código y evidencia, marcar claramente los cortes históricos y mantener vínculos entre versión/APK/prueba. Este documento explica el inventario, pero no sustituye por sí solo toda esa reconciliación. [Inventario vigente](KNOWN-REMAINING.md), [HANDOFF](../HANDOFF.md).

## 21. Aceptación real del editor de puntos — cerrada con alcance probado

**Ya se comprobó:** edición X=91 desde RC+, archivo Android de 2097 bytes idéntico, dos rutas reales con salidas 63/4/91 y conservación de datos durante la recuperación de aquella sesión.

**Qué falta aquí:** nada para ese caso aceptado. No se debe volver a presentarlo como pendiente completo.

**Consecuencia:** el punto 1 tiene evidencia en el dispositivo, no únicamente tests locales. **Cierre comprobado:** queda como regresión para cambios del editor, transferencia o persistencia; los proyectos distintos y operaciones nuevas se prueban en 28 y 2. [Informe de aceptación](superpowers/reports/2026-12-31-partial-points-editor-acceptance.md).

## 22. Equivalencia numérica y cinemática restante

**Ya existe:** implementación y pruebas de muchas expresiones, configuraciones, movimientos y transformaciones; parte tiene aceptación real.

**Falta demostrar:** orden de efectos laterales en arrays, conservación multidimensional de Redim Preserve, empates/casos singulares, TLV/TLW en Android y funciones matemáticas aún no ejercitadas, además de más poses de calibración.

**Consecuencia:** una prueba básica correcta no cubre todos los cambios de orientación o situaciones límite. Aquí parte del trabajo es verificar equivalencia, no volver a implementar lo que ya existe.

**Para cerrarlo:** comparar casos determinados contra referencia nativa y ejecutar las transformaciones correspondientes desde RC+ en Android, documentando tolerancias y rechazos conservadores. [Arreglos](superpowers/reports/2026-12-24-preserved-inventory.md#compatibility-boundaries), [Here/herramienta](superpowers/reports/2026-12-30-here-tool-inspection.md).

## 23. Guardado/importación con proveedores de archivos reales

**Ya se comprobó:** restauración privada de proyectos/puntos y persistencia de SavePoints en casos aceptados.

**Falta probar:** cancelar el selector, permisos revocados, archivos anidados u opacos, UTF-8 inválido, conflictos de nombre, escritura parcial, Save/Discard/Cancel y rotación durante guardado; también memoria con proyectos grandes.

**Consecuencia:** guardar dentro de la app no garantiza que exportar mediante cualquier proveedor de Android sea igual de confiable.

**Para cerrarlo:** ejecutar esa matriz identificando dispositivo, versión Android y proveedor; demostrar que el archivo final es correcto o que el fallo deja intacto el original, sin pérdida silenciosa. Son pruebas reales, no sólo del codec. [Matriz pendiente](PERSISTENCE.md#device-acceptance--not-executed-in-this-environment).

## 24. Transporte en otros dispositivos y ante fallos reales

**Ya se aceptó:** conexión/ejecución USB, Bluetooth en una combinación de hardware y recuperación después de retirar el USB virtual durante movimiento. Android conservó la postura y se pudo recompilar y ejecutar sin reiniciar apps.

**Falta:** comprobar comportamiento ante pérdidas genuinas de USB/ADB y autorización, y ampliar las versiones/radios que se declaren compatibles. Wi-Fi depende primero del 17.

**Consecuencia:** retirar el USB virtual en Windows prueba una capa distinta de perder físicamente datos/alimentación del cable. No permite prometer recuperación de cualquier fallo de dispositivo.

**Para cerrarlo:** pruebas sobre las combinaciones declaradas, registrando errores, reconexión, estado conservado y ejecución posterior. Sin conmutación automática de transporte ni obligación artificial de 30 minutos. [Corte virtual aceptado](superpowers/reports/2027-01-02-active-virtual-usb-cut.md).

## 25. RC+ visible, memoria retenida e interfaz completa — investigación activa

**Ya se sabe:** las consultas UIA de nuestra herramienta produjeron carga de CPU en RC+, pero esa carga y la memoria retenida son problemas distintos. Al iniciar la nueva comparación, el ayudante anterior ya había terminado y RC+ conservaba unos 2,870 GB de memoria privada y 413.644 envolturas COM (CCW). Una recolección completa de memoria medida en 60,6 ms no las liberó. Los metadatos observados incluyeron 233.130 objetos FragmentUIAProviderProxy y 170.009 ValueListItemUIAProviderStub de Infragistics 19.2, relacionados con accesibilidad. La captura fue parcial y perdió 277 eventos: estos datos no permiten atribuirles los 2,87 GB completos.

Cerrar y reabrir sólo el proyecto aislado RAUsbLab tampoco recuperó esa memoria: RC+ seguía en unos 2,871 GB y 414.667 CCW, con el mismo proceso y sin reiniciar las aplicaciones. No se ha encontrado una vía externa soportada para liberar esa retención mientras RC+ sigue abierto. Minimizar reduce la carga observada, pero no resuelve la memoria ni satisface la petición de trabajar con la ventana visible.

**Falta:** resolver la retención y las trabas con RC+ visible, sin confundir una reducción de CPU con memoria recuperada. También sigue pendiente la matriz de pantallas, tacto, teclado, orientación, accesibilidad y cambios de experiencia. La nueva tarea sí compiló y terminó en Android sin reiniciar apps (70,353 s; salidas 63/4/91), pero la memoria final fue 2,876 GB y 428.570 CCW. Hubo capturas/foco imperfectos de la herramienta y la comprobación adicional de Pausa no quedó validada; no es una aceptación de fluidez sostenida ni una reparación.

**Consecuencia:** compilar o mover correctamente no basta si la ventana tarda en responder; cerrar únicamente el proyecto tampoco permite afirmar que el problema quedó reparado.

**Para cerrarlo:** demostrar una corrección con mediciones antes/después de memoria privada, objetos retenidos y CPU, acciones nativas con la ventana visible y una tarea en Android sin reiniciar apps ni perder estado. Las demás interfaces necesitan su propia matriz; el bloqueo horizontal 0/1 conservado en las pruebas anteriores no certifica todos los layouts. [Investigación de retención y límites](superpowers/reports/2027-01-02-rc-retained-uia.md), [comparación anterior de CPU](superpowers/reports/2027-01-02-rc-uia-mitigation.md).

## 26. Aceptación integral de una versión

**Ya hay:** 1304 pruebas aprobadas y una omitida para el APK del último checkpoint, además de aceptaciones reales de funciones y recuperaciones concretas. El factor previo al inicio y su conservación al reconectar están probados.

**Falta:** cerrar el conjunto de escenarios de la versión declarada: tareas distintas, errores, pausa/cancelación/reinicio, colisión, persistencia y recuperación. El cambio de velocidad durante ejecución sigue fuera de lo soportado y requeriría implementación y prueba propias.

**Consecuencia:** pasar la suite o una ruta no demuestra que todas las funciones de una entrega trabajen juntas.

**Para cerrarlo:** asociar commit/APK a una matriz con resultados verificables y límites explícitos, corregir los casos fallidos y repetir sólo lo afectado. No reabrir como ausentes las funciones aceptadas ni declarar paridad total con Epson. [Aceptación reciente](superpowers/reports/2027-01-02-active-virtual-usb-cut.md), [HANDOFF](../HANDOFF.md).

## 27. Recuperar puntos de proyectos antiguos

**Ya funciona:** el aislamiento nuevo por nombre más GUID del proyecto; los archivos antiguos se conservan.

**Falta:** un flujo explícito para elegir los puntos anteriores, revisar destino/conflictos y asociarlos al proyecto correcto. No se adoptan automáticamente porque proyectos distintos pueden compartir nombre.

**Consecuencia:** algunos puntos antiguos pueden no aparecer en el proyecto nuevo aunque sigan guardados. No significa que se hayan borrado.

**Para cerrarlo:** migrar con origen/destino visibles, conservar el archivo original, resolver conflictos y verificar la recuperación después de reiniciar en una prueba específica de migración. [Aislamiento y legado](../app/src/test/java/mx/youteachtk/epsonrasimulator/epson/protocol/EpsonPointProjectIsolationTest.kt).

## 28. Cambiar entre proyectos reales de RC+

**Ya se implementó:** invalidación de programa, descarga y edición al cambiar la identidad/generación; hay pruebas locales de aislamiento.

**Falta:** aceptar el recorrido completo con dos proyectos de Windows y GUID distintos, incluidos nombres repetidos, cambio de ida/vuelta y reconexión. También revisar el rebuild adicional cuando sea necesario.

**Consecuencia:** no basta con ejecutar siempre RAUsbLab para asegurar que al cambiar de proyecto se usen sus puntos y programa, sin mezclar datos anteriores.

**Para cerrarlo:** compilar/ejecutar A, cambiar a B, regresar a A y comprobar identidades, puntos y resultados en Android. Usar copias aisladas; no alterar el programa original del usuario. [Estado del editor](../app/src/test/java/mx/youteachtk/epsonrasimulator/epson/protocol/EpsonPointEditorStateTest.kt).

## 29. Reconexión lógica en la misma importación USB — cerrada con alcance probado

**Ya se corrigió y comprobó:** saludo y renovación de sesión, incluido el campo de cabecera no cero que envía RC+. La desconexión lógica durante movimiento detuvo Android; reconectar conservó postura, puntos y factor 10. RC+ recompiló y ejecutó de nuevo sin reiniciar apps ni reimportar USB.

**Qué falta aquí:** nada para ese recorrido aceptado. Los fallos físicos pertenecen a 16/24, las trabas a 25 y el corte del USB virtual con reimportación es una prueba adicional distinta.

**Consecuencia:** desconectar/reconectar desde RC+ ya no obliga por ese caso a reiniciar la app. **Cierre comprobado:** movimiento detenido, ausencia de reanudación automática, compilación y tarea positiva con salidas correctas. [Aceptación y límites](superpowers/reports/2027-01-01-ui-speed-active-reconnect.md).

## Cómo decidir el siguiente trabajo

La petición activa corresponde al **25**, con validación del **26**: corregir el uso de memoria y la respuesta de RC+ visible, y probar una tarea real en Android sin reiniciar las aplicaciones. Los resultados nuevos deben actualizar ese estado antes de presentar el bloque como cerrado.

Para avanzar después hacia una bodega simulada general, hay que elegir una tarea concreta y comprobar qué instrucciones de 2–7 necesita, qué objetos requiere del 9 y cómo los sujetan y detectan 10–11. Esa selección evita confundir una demo de movimiento con una celda programable completa. El programa original se mantiene fuera de las pruebas; se utilizan proyectos aislados y sólo simulación.
