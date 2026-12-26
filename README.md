# DeltaX-PeopleOps

Plataforma experimental de conciencia situacional, protección de personas y coordinación de operaciones agrícolas, comunitarias y humanitarias en tiempo real. Las personas son el objetivo; la tecnología y la información territorial son los medios.

## Alcance / Scope

El Salvador, Perú, República Dominicana y Panamá. Interfaz en español e inglés. Trabaja con los territorios del maestro de DeltaX-MRV, con datos autorizados o sintéticos identificados.

Experimental platform for situational awareness, human protection and coordination of agricultural, community and humanitarian field operations. People are the focus; technology and territorial information support them.

## Desarrollo autorizado — 13 de diciembre de 2026

1. Limpiar exclusivamente los archivos del proyecto anterior cuyo traslado se haya verificado.
2. Actualizar identidad y documentación.
3. Examinar ATAK-CIV y TAK Server originales.
4. Reutilizar componentes pertinentes con sus licencias.
5. Definir arquitectura de motores, datos y comunicaciones.
6. Gestionar personas y equipos.
7. Identificar necesidades de familias.
8. Incorporar comunidades, servicios e infraestructura.
9. Compartir ubicación con consentimiento y permisos.
10. Incorporar cartografía satelital autorizada.
11. Representar infraestructura rural.
12. Incorporar comunicaciones.
13. Coordinar operaciones.
14. Gestionar emergencias y asistencia.
15. Gestionar recursos.
16. Integrar sensores y cámaras.
17. Visualizar territorios en 3D.
18. Implementar operación sin conexión y sincronización.
19. Incorporar controles de seguridad, privacidad y trazabilidad.
20. Integrar motores existentes de DeltaX sin duplicar ni modificar otros repositorios.
21. Cubrir los cuatro países definidos.
22. Evaluar compatibilidad con WFP y AFCIA; no implica certificación.
23. Desarrollar interfaz bilingüe funcional.
24. Preparar la demostración con un territorio del maestro.
25. Ejecutar pruebas funcionales y de integración.
26. Publicar y verificar aplicación web y móvil.

## Referencias originales

- [ATAK-CIV](https://github.com/TAK-Product-Center/atak-civ)
- [TAK Server](https://github.com/TAK-Product-Center/Server)

OpenStreetMap queda autorizado exclusivamente para la demostración de Panamá (13 de diciembre de 2026). No se utiliza como fuente para los demás países ni se descargan teselas para uso offline. No se publicarán datos personales sensibles en GitHub. Cualquier reutilización de código conservará los avisos y cumplirá las licencias aplicables. Se incorporaron diez esquemas originales TAK en vendor/atak-civ/takproto, con licencia y revisión de origen.

## Demostración de Panamá

En docs/peopleops/ se incluye un mapa de Ciudad de Panamá mediante MapLibre GL y cinco estilos vectoriales más el modo nocturno rojo de VersaTiles basados en OpenStreetMap (estilo operacional oscuro predeterminado), que se activa a solicitud del usuario. Requiere Internet; no incorpora datos personales ni capas de otras comunidades. [Documentación](research/panama-demo.md).

## Visualización nocturna

Modos operacional oscuro, nocturno de alto contraste y nocturno rojo; intensidad ajustable del mapa (15–100%), tamaño de símbolos (80–180%) y controles separados de caminos y senderos. Visor local y mapa panameño comparten ajustes. El filtro rojo solo altera la presentación, no detecta objetos. Ver [documentación](research/night-visibility.md).

## Emergencias

Simulación de incidentes con registro, recepción, atención y cierre. [Documentación](research/incidents.md). No envía alertas reales.

## Sensores ambientales

Importación local de las mediciones CSV de DeltaX CO₂, estadísticas y gráfico temporal. No se duplican controladores ni se modifica el repositorio del sensor. [Documentación](research/sensors.md).

## Servidor propio DeltaX-PeopleOps

Objetivo confirmado el 14 de diciembre de 2026: infraestructura propia, sin depender de un servicio administrado por TAK. API local de demostración en server/, con intercambio de eventos sintéticos autenticado y persistencia SQLite opcional, TLS y permisos por rol. [Arquitectura y alcance](research/peopleops-server.md). Pendientes conexión con interfaz, interoperabilidad TAK y despliegue seguro.

## DeltaX Treasure Hunt

Juego virtual de biodiversidad y carbono, con cuatro estaciones, pistas, códigos, equipos, cronómetro de clasificación local y funcionamiento offline tras primera carga. [Documentación](research/treasure-hunt.md). Editor de estaciones georreferenciadas y GPS bajo permiso explícito, cálculo local de distancia y rumbo. Lector QR local por cámara o imagen y generador de tarjetas imprimibles incorporados. Visor de tesoros 3D con superposición sobre marcadores QR por cámara o imagen incorporado; seguimiento espacial y sincronización pendientes.

## DeltaX Spatial Engine

Modo WebXR inmersivo experimental para detección de superficies mediante hit-test, objetos 3D en referencia local y medición aproximada entre dos puntos, profundidad y contornos de planos opcionales, captura explícita, malla experimental por cuadrícula/planos, visor orbital y exportaciones PLY/OBJ locales e importación de geometrías externas ASCII PLY/OBJ triangulares con unidad declarada. Requiere runtime compatible; sin datos enviados. [Documentación](research/spatial-engine.md). Prueba física pendiente.

## Fotogrametría

Ejecutor experimental de reconstrucción dispersa calibrada de dos vistas y multivista de 3–20 imágenes, con OpenCV, salida PLY y correspondencias para el visor semántico. Validación geométrica sintética local realizada; fotografías reales y calibración pendientes. Exporta poses, observaciones y colores de cámara a formato COLMAP local con verificación SHA-256 de fotografías; pruebas de exportación aprobadas (49379862456). Adaptador local a gsplat incorporado; entrenamiento GPU y visualización Gaussian pendientes. [Documentación](research/spatial-engine.md).

## Estado

Diez esquemas TAK originales importados. Motores de coordinación, gestión comunitaria, exportación XML CoT, cartografía esquemática, historial local y recursos/entregas sintéticos en docs/peopleops/. 288 comprobaciones de lógica acumuladas ejecutadas en JavaScript aislado. GitHub Actions 49186325892 aprobó validación y navegador móvil de la versión anterior, incluidos controles nocturnos locales, emergencias, recursos y offline. GitHub Actions 49261566025 confirmó la validación de sensores. GitHub Actions 49280436234 aprobó el intercambio HTTP del servidor propio. GitHub Actions 49288651808 aprobó persistencia y reinicio. GitHub Actions 49299208771 aprobó HTTPS y roles. GitHub Actions 49315794262 aprobó Treasure Hunt virtual. GitHub Actions 49316755709 aprobó el modo de terreno con GPS simulado. GitHub Actions 49328040947 aprobó la lectura QR desde una imagen. GitHub Actions 49329372612 aprobó el generador QR y su lectura. GitHub Actions 49330579978 aprobó visor 3D por QR. GitHub Actions 49332007106 aprobó disponibilidad inicial del motor espacial. GitHub Actions 49340297500 aprobó geometría y estado del navegador. GitHub Actions 49367904764 aprobó mallas y visor orbital. GitHub Actions 49369946510 aprobó importación PLY/OBJ. GitHub Actions 49374290030 aprobó el visor de resultados visuales. CI 49378771999 aprobado (validación habitual de interfaz y lógica); fotogrametría incorporada explícitamente al workflow en la fase 8. Recuperación y validación de modelos reales diferidas al otro computador (issue #3). No hay interoperabilidad TAK verificada, cartografía satelital georreferenciada, sincronización ni publicación verificada de la nueva aplicación. La limpieza de archivos heredados espera comprobar el destino de la fusión. No se declara conformidad WFP/AFCIA.

Documentación: [arquitectura](research/architecture.md), [demo comunitaria](research/community-demo.md), [operación desconectada](research/offline-geo.md), [recursos](research/resources.md).

## Prueba gratuita en Colab

[Cuaderno de prueba GPU Gaussian Splatting](https://colab.research.google.com/github/CarlosVargasM/DeltaX-PeopleOps/blob/main/photogrammetry/DeltaX_Gaussian_Colab.ipynb). Solo nivel gratuito; escena sintética, sin datos privados. Ejecución GPU pendiente.

## Fase 11 · Gaussian Splatting

Visor orbital local PLY binario, aproximación SH0. Prueba Colab Tesla T4 completada: MSE reducido 95,70%; evidencia y validación SHA-256 en `research/colab-gaussian-validation.json`. No implica reconstrucción real ni render fotorrealista. Sin infraestructura pagada.

Fase 12: perspectiva, covarianza proyectada y SH direccional hasta grado 3; modo ortográfico comparativo. Visor local aproximado, no fotorrealismo certificado.

[Prueba gratuita de SAM 3, DINOv3 y semántica 3D (fases 5–6)](https://colab.research.google.com/github/CarlosVargasM/DeltaX-PeopleOps/blob/main/vision/DeltaX_Vision_Colab.ipynb). Requiere acceso aprobado a los pesos y GPU gratuita; inferencia real, geometría sintética.

Validación Colab fases 5–6: inferencia real SAM3/DINOv3 y asociación de 1208/4096 puntos UV sintéticos comprobadas. Evidencia numérica en `research/colab-vision-validation.json`. Registro físico y almacenamiento persistente de pesos pendientes.

Fase 13: ficha de gemelo digital local con SHA-256, reutilización de visores Gaussian/geométrico/semántico y enlace por país a Territory3D; maestros MRV referenciados, no duplicados. Marcos locales sin registro mutuo.

Fase 14: georreferenciación por controles 3D, WGS84 elipsoidal, RMSE ajuste/chequeo y GeoJSON por archivo SHA-256; no certificada, controles reales pendientes.

Fase 15: superposición de índices MRV y capas numéricas normalizadas sobre puntos georreferenciados, fecha/cobertura/calidad y procedencia, visor orbital y GeoJSON. Sin imágenes ni extrapolación; conectores CFD y datos ambientales reales pendientes.

Fase 16: AR territorial WebXR con alineación manual por controles, capa ambiental de puntos y calidad; sin GPS automático, sin certificación ni prueba física todavía.

Fase 17 (parte 1): adaptador de resultados CFD numéricos y visor temporal local, sin duplicar el motor; [pauta de pruebas físicas 19–20 diciembre](research/physical-test-2026-12-19.md). Conexiones directas pendientes.

Fase 17: adaptador de SQLite numérico EarthEngine para tres áreas de Panamá, soportes nativos con máscara y SHA-256, GeoJSON compatible con Environmental Overlay. CFD existente validado por CI; prueba con archivos territoriales reales pendiente.

Fase 17 parte 2: puente SQLite numérico EarthEngine (solo lectura) para tres sitios Panamá y comprobación de archivos CFD archivados mediante GitHub Actions. Sin solicitudes nuevas a EarthEngine ni imágenes.

## Núcleo Android · chat Bluetooth

Prototipo nativo de chat RFCOMM seguro, contactos emparejados autorizados, SQLite, recibos y reintentos en primer plano. [Alcance y prueba física](research/android-bluetooth-chat.md). APK de depuración y pruebas JVM en CI; sin integración mapa ni datos móviles todavía. Interfaz operacional inspirada en ATAK, no Bloomberg.

Fase 18: panel demostración Panamá para los tres IDs del piloto, importación de CFD por sitio y capa numérica, reproducción temporal y acceso a gemelo/AR. Archivos reales deben importarse; pruebas físicas pendientes.

Android 0.2: mapa vectorial de perímetros demo Panamá, herramientas de zoom, marcadores locales, GPS consentido y chat Bluetooth en la misma pantalla. [Alcance](research/android-operational-map.md). Sin mapa base, ni ubicación compartida, ni validación física todavía.

Android 0.3: linterna nativa, marcas persistentes y envío explícito de marcas por Bluetooth con recibos. [Alcance](research/android-field-tools.md). Pruebas físicas pendientes.

## Sistema visual reutilizable PeopleOps — identidad natural Android

[Especificación principal](docs/design-system/README.md) · [referencia visual](https://carlosvargasm.github.io/DeltaX-PeopleOps/design-system/) · [tokens JSON](docs/design-system/tokens.json) · [CSS reutilizable](docs/design-system/peopleops-mobile.css). Identidad de la bienvenida Android v0.15 AFCIA verificada desde APK: logo e icono DeltaX originales, textura, tamaños nativos, tipografía, colores y controles ES/EN. Se conserva el [cockpit web V29](docs/design-system/cockpit-v29.md) como referencia secundaria. No se modificaron las aplicaciones ni sus motores.
