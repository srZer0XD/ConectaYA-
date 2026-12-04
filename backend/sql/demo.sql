-- Datos ficticios para la demostración local. No modifica cuentas existentes.
DO $demo$
DECLARE
  cliente bigint;
  usuario bigint;
  profesional bigint;
  reserva bigint;
BEGIN
  IF EXISTS (SELECT 1 FROM usuarios) THEN
    RAISE NOTICE 'La base ya tiene usuarios. Se omite la carga de demostración.';
    RETURN;
  END IF;

  INSERT INTO categorias_servicio(nombre,descripcion) VALUES
    ('Turismo','Tours y excursiones'),('Fotografía','Sesiones y cobertura fotográfica'),
    ('Transporte','Traslados y transporte privado'),('Guía local','Recorridos con guías de la zona'),
    ('Otros','Otros servicios')
    ON CONFLICT(nombre) DO NOTHING;

  INSERT INTO usuarios(nombre,apellido,email,password_hash,rol,telefono) VALUES
    ('Admin','ConectaYa','admin@conectaya.com',crypt('Admin123',gen_salt('bf',10)),'administrador','900000000');
  INSERT INTO usuarios(nombre,apellido,email,password_hash,rol,telefono) VALUES
    ('Carlos','Gómez','cliente@conectaya.com',crypt('Cliente123',gen_salt('bf',10)),'cliente','987654321')
    RETURNING id_usuario INTO cliente;


  INSERT INTO usuarios(nombre,apellido,email,password_hash,rol,telefono)
    VALUES('Ángelo','León','angelo@conectaya.com',crypt('Pro12345',gen_salt('bf',10)),'profesional','987000111')
    RETURNING id_usuario INTO usuario;
  INSERT INTO profesionales(id_usuario,titulo,descripcion,experiencia_anios,estado)
    VALUES(usuario,'Guía oficial de Turismo','Soy guía local de Cusco y me apasiona compartir la historia, la cultura y las tradiciones de mi ciudad.',6,'activo') RETURNING id_profesional INTO profesional;
  INSERT INTO ubicaciones_profesional(id_profesional,direccion,distrito,provincia,departamento)
    VALUES(profesional,'Plaza de Armas s/n','Cusco','Cusco','Cusco');
  INSERT INTO contactos_profesional(id_profesional,tipo_contacto,valor,es_principal) VALUES
    (profesional,'email','angelo@conectaya.com',TRUE),(profesional,'telefono','987000111',FALSE),
    (profesional,'whatsapp','987000111',FALSE);
  INSERT INTO documentos_profesional(id_profesional,tipo_documento,numero_documento,ruta_archivo,estado_validacion,fecha_validacion)
    VALUES(profesional,'DNI','70000001','demo.pdf','aprobado',CURRENT_TIMESTAMP);
  INSERT INTO disponibilidad_profesional(id_profesional,dia_semana,hora_inicio,hora_fin)
    SELECT profesional,dia,'08:00','18:00' FROM generate_series(1,6) dia;
  INSERT INTO servicios(id_profesional,id_categoria,nombre,descripcion,precio,duracion_minutos)
    SELECT profesional,id_categoria,'Tour guiado centro histórico','Recorrido por la Plaza de Armas, San Blas y el mercado local.',80,180
    FROM categorias_servicio WHERE nombre='Guía local';
  INSERT INTO servicios(id_profesional,id_categoria,nombre,descripcion,precio,duracion_minutos)
    SELECT profesional,id_categoria,'Machu Picchu día completo','Visita guiada a la ciudadela con transporte incluido.',180,480
    FROM categorias_servicio WHERE nombre='Turismo';
  INSERT INTO reservas(id_cliente,id_profesional,id_servicio,fecha_hora_inicio,fecha_hora_fin,estado,fecha_respuesta)
    SELECT cliente,profesional,id_servicio,
      ((current_date - 1) + time '10:00') AT TIME ZONE 'America/Lima',
      ((current_date - 1) + time '10:00' + make_interval(mins => 180)) AT TIME ZONE 'America/Lima',
      'completada',CURRENT_TIMESTAMP FROM servicios WHERE id_profesional=profesional AND nombre='Tour guiado centro histórico'
    RETURNING id_reserva INTO reserva;
  INSERT INTO calificaciones(id_reserva,id_cliente,id_profesional,puntuacion,comentario)
    VALUES(reserva,cliente,profesional,5,'Excelente guía, conoce muy bien la historia de Cusco.');
  INSERT INTO reservas(id_cliente,id_profesional,id_servicio,fecha_hora_inicio,fecha_hora_fin,estado,fecha_respuesta)
    SELECT cliente,profesional,id_servicio,
      ((current_date - 2) + time '10:00') AT TIME ZONE 'America/Lima',
      ((current_date - 2) + time '10:00' + make_interval(mins => 180)) AT TIME ZONE 'America/Lima',
      'completada',CURRENT_TIMESTAMP FROM servicios WHERE id_profesional=profesional AND nombre='Tour guiado centro histórico'
    RETURNING id_reserva INTO reserva;
  INSERT INTO calificaciones(id_reserva,id_cliente,id_profesional,puntuacion,comentario)
    VALUES(reserva,cliente,profesional,5,'Puntual y muy amable. Totalmente recomendado.');
  INSERT INTO reservas(id_cliente,id_profesional,id_servicio,fecha_hora_inicio,fecha_hora_fin,estado,fecha_respuesta)
    SELECT cliente,profesional,id_servicio,
      ((current_date - 3) + time '10:00') AT TIME ZONE 'America/Lima',
      ((current_date - 3) + time '10:00' + make_interval(mins => 180)) AT TIME ZONE 'America/Lima',
      'completada',CURRENT_TIMESTAMP FROM servicios WHERE id_profesional=profesional AND nombre='Tour guiado centro histórico'
    RETURNING id_reserva INTO reserva;
  INSERT INTO calificaciones(id_reserva,id_cliente,id_profesional,puntuacion,comentario)
    VALUES(reserva,cliente,profesional,4,'Buen recorrido, aunque el grupo era algo grande.');

  INSERT INTO usuarios(nombre,apellido,email,password_hash,rol,telefono)
    VALUES('Rosa','Quispe','rosa@conectaya.com',crypt('Pro12345',gen_salt('bf',10)),'profesional','987000112')
    RETURNING id_usuario INTO usuario;
  INSERT INTO profesionales(id_usuario,titulo,descripcion,experiencia_anios,estado)
    VALUES(usuario,'Fotógrafa profesional','Fotografía turística y retratos en los lugares más emblemáticos de Cusco.',4,'activo') RETURNING id_profesional INTO profesional;
  INSERT INTO ubicaciones_profesional(id_profesional,direccion,distrito,provincia,departamento)
    VALUES(profesional,'Av. El Sol 450','Cusco','Cusco','Cusco');
  INSERT INTO contactos_profesional(id_profesional,tipo_contacto,valor,es_principal) VALUES
    (profesional,'email','rosa@conectaya.com',TRUE),(profesional,'telefono','987000111',FALSE),
    (profesional,'whatsapp','987000111',FALSE);
  INSERT INTO documentos_profesional(id_profesional,tipo_documento,numero_documento,ruta_archivo,estado_validacion,fecha_validacion)
    VALUES(profesional,'DNI','70000002','demo.pdf','aprobado',CURRENT_TIMESTAMP);
  INSERT INTO disponibilidad_profesional(id_profesional,dia_semana,hora_inicio,hora_fin)
    SELECT profesional,dia,'08:00','18:00' FROM generate_series(1,6) dia;
  INSERT INTO servicios(id_profesional,id_categoria,nombre,descripcion,precio,duracion_minutos)
    SELECT profesional,id_categoria,'Sesión de fotografía turística','Una hora de sesión con 30 fotos editadas.',100,60
    FROM categorias_servicio WHERE nombre='Fotografía';
  INSERT INTO reservas(id_cliente,id_profesional,id_servicio,fecha_hora_inicio,fecha_hora_fin,estado,fecha_respuesta)
    SELECT cliente,profesional,id_servicio,
      ((current_date - 4) + time '10:00') AT TIME ZONE 'America/Lima',
      ((current_date - 4) + time '10:00' + make_interval(mins => 60)) AT TIME ZONE 'America/Lima',
      'completada',CURRENT_TIMESTAMP FROM servicios WHERE id_profesional=profesional AND nombre='Sesión de fotografía turística'
    RETURNING id_reserva INTO reserva;
  INSERT INTO calificaciones(id_reserva,id_cliente,id_profesional,puntuacion,comentario)
    VALUES(reserva,cliente,profesional,5,'Fotos hermosas, muy profesional.');

  INSERT INTO usuarios(nombre,apellido,email,password_hash,rol,telefono)
    VALUES('Mario','Vega','mario@conectaya.com',crypt('Pro12345',gen_salt('bf',10)),'profesional','987000113')
    RETURNING id_usuario INTO usuario;
  INSERT INTO profesionales(id_usuario,titulo,descripcion,experiencia_anios,estado)
    VALUES(usuario,'Conductor turístico','Transporte privado y seguro por el Valle Sagrado.',8,'activo') RETURNING id_profesional INTO profesional;
  INSERT INTO ubicaciones_profesional(id_profesional,direccion,distrito,provincia,departamento)
    VALUES(profesional,'Calle Saphi 210','Cusco','Cusco','Cusco');
  INSERT INTO contactos_profesional(id_profesional,tipo_contacto,valor,es_principal) VALUES
    (profesional,'email','mario@conectaya.com',TRUE),(profesional,'telefono','987000111',FALSE),
    (profesional,'whatsapp','987000111',FALSE);
  INSERT INTO documentos_profesional(id_profesional,tipo_documento,numero_documento,ruta_archivo,estado_validacion,fecha_validacion)
    VALUES(profesional,'DNI','70000003','demo.pdf','aprobado',CURRENT_TIMESTAMP);
  INSERT INTO disponibilidad_profesional(id_profesional,dia_semana,hora_inicio,hora_fin)
    SELECT profesional,dia,'08:00','18:00' FROM generate_series(1,6) dia;
  INSERT INTO servicios(id_profesional,id_categoria,nombre,descripcion,precio,duracion_minutos)
    SELECT profesional,id_categoria,'Transporte privado ida y vuelta','Vehículo cómodo para hasta 4 personas.',50,240
    FROM categorias_servicio WHERE nombre='Transporte';
  INSERT INTO reservas(id_cliente,id_profesional,id_servicio,fecha_hora_inicio,fecha_hora_fin,estado,fecha_respuesta)
    SELECT cliente,profesional,id_servicio,
      ((current_date - 5) + time '10:00') AT TIME ZONE 'America/Lima',
      ((current_date - 5) + time '10:00' + make_interval(mins => 240)) AT TIME ZONE 'America/Lima',
      'completada',CURRENT_TIMESTAMP FROM servicios WHERE id_profesional=profesional AND nombre='Transporte privado ida y vuelta'
    RETURNING id_reserva INTO reserva;
  INSERT INTO calificaciones(id_reserva,id_cliente,id_profesional,puntuacion,comentario)
    VALUES(reserva,cliente,profesional,4,'Viaje cómodo y seguro.');

  INSERT INTO usuarios(nombre,apellido,email,password_hash,rol,telefono)
    VALUES('Lucía','Paredes','lucia@conectaya.com',crypt('Pro12345',gen_salt('bf',10)),'profesional','987000114')
    RETURNING id_usuario INTO usuario;
  INSERT INTO profesionales(id_usuario,titulo,descripcion,experiencia_anios,estado)
    VALUES(usuario,'Fotógrafa','Sesiones fotográficas en Miraflores y Barranco.',3,'activo') RETURNING id_profesional INTO profesional;
  INSERT INTO ubicaciones_profesional(id_profesional,direccion,distrito,provincia,departamento)
    VALUES(profesional,'Av. Larco 345','Miraflores','Lima','Lima');
  INSERT INTO contactos_profesional(id_profesional,tipo_contacto,valor,es_principal) VALUES
    (profesional,'email','lucia@conectaya.com',TRUE),(profesional,'telefono','987000111',FALSE),
    (profesional,'whatsapp','987000111',FALSE);
  INSERT INTO documentos_profesional(id_profesional,tipo_documento,numero_documento,ruta_archivo,estado_validacion,fecha_validacion)
    VALUES(profesional,'DNI','70000004','demo.pdf','aprobado',CURRENT_TIMESTAMP);
  INSERT INTO disponibilidad_profesional(id_profesional,dia_semana,hora_inicio,hora_fin)
    SELECT profesional,dia,'08:00','18:00' FROM generate_series(1,6) dia;
  INSERT INTO servicios(id_profesional,id_categoria,nombre,descripcion,precio,duracion_minutos)
    SELECT profesional,id_categoria,'Sesión fotográfica en Miraflores','Sesión de 90 minutos en exteriores.',120,90
    FROM categorias_servicio WHERE nombre='Fotografía';
  INSERT INTO reservas(id_cliente,id_profesional,id_servicio,fecha_hora_inicio,fecha_hora_fin,estado,fecha_respuesta)
    SELECT cliente,profesional,id_servicio,
      ((current_date - 6) + time '10:00') AT TIME ZONE 'America/Lima',
      ((current_date - 6) + time '10:00' + make_interval(mins => 90)) AT TIME ZONE 'America/Lima',
      'completada',CURRENT_TIMESTAMP FROM servicios WHERE id_profesional=profesional AND nombre='Sesión fotográfica en Miraflores'
    RETURNING id_reserva INTO reserva;
  INSERT INTO calificaciones(id_reserva,id_cliente,id_profesional,puntuacion,comentario)
    VALUES(reserva,cliente,profesional,5,'Gran sesión, quedé feliz con las fotos.');
END;
$demo$;
