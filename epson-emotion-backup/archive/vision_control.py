# Epson Emotion - Python 3.12 / MediaPipe 0.10.21
import math
import time
import tkinter as tk
from tkinter import ttk
import cv2
import mediapipe as mp
import serial
from serial.tools import list_ports
from PIL import Image, ImageTk

NOMBRES = {1: "Pulgar arriba / Feliz", 2: "Pulgar abajo / Triste",
           3: "Peace / Corazon", 4: "Dedo medio / FUCK YOU TOO"}
TIEMPO = 5.0

# Coordenadas de los mismos trazos de Main.prg (mm).
CARA = [[(44.0, 0.0), (43.15, 8.58), (40.65, 16.84), (36.58, 24.45), (31.11, 31.11), (24.45, 36.58), (16.84, 40.65),
  (8.58, 43.15), (0.0, 44.0), (-8.58, 43.15), (-16.84, 40.65), (-24.45, 36.58), (-31.11, 31.11),
  (-36.58, 24.45), (-40.65, 16.84), (-43.15, 8.58), (-44.0, 0.0), (-43.15, -8.58), (-40.65, -16.84),
  (-36.58, -24.45), (-31.11, -31.11), (-24.45, -36.58), (-16.84, -40.65), (-8.58, -43.15), (-0.0, -44.0),
  (8.58, -43.15), (16.84, -40.65), (24.45, -36.58), (31.11, -31.11), (36.58, -24.45), (40.65, -16.84),
  (43.15, -8.58), (44.0, -0.0)],
 [(-12.0, 12.0), (-12.57, 14.35), (-14.07, 15.8), (-15.93, 15.8), (-17.43, 14.35), (-18.0, 12.0),
  (-17.43, 9.65), (-15.93, 8.2), (-14.07, 8.2), (-12.57, 9.65), (-12.0, 12.0)],
 [(18.0, 12.0), (17.43, 14.35), (15.93, 15.8), (14.07, 15.8), (12.57, 14.35), (12.0, 12.0), (12.57, 9.65),
  (14.07, 8.2), (15.93, 8.2), (17.43, 9.65), (18.0, 12.0)]]
BOCA_FELIZ = [[(-20.85, -12.03), (-19.26, -14.38), (-17.29, -16.53), (-14.98, -18.42), (-12.36, -20.02), (-9.49, -21.31),
  (-6.44, -22.24), (-3.25, -22.81), (-0.0, -23.0), (3.25, -22.81), (6.44, -22.24), (9.49, -21.31),
  (12.36, -20.02), (14.98, -18.42), (17.29, -16.53), (19.26, -14.38), (20.85, -12.03)]]
BOCA_TRISTE = [[(20.85, -22.97), (19.26, -20.62), (17.29, -18.47), (14.98, -16.58), (12.36, -14.98), (9.49, -13.69),
  (6.44, -12.76), (3.25, -12.19), (0.0, -12.0), (-3.25, -12.19), (-6.44, -12.76), (-9.49, -13.69),
  (-12.36, -14.98), (-14.98, -16.58), (-17.29, -18.47), (-19.26, -20.62), (-20.85, -22.97)]]
CORAZON = [[(0.0, 20.25), (0.16, 21.56), (1.25, 25.11), (3.97, 29.9), (8.61, 34.56), (14.99, 37.76), (22.45, 38.53),
  (29.99, 36.48), (36.47, 31.83), (40.85, 25.25), (42.4, 17.6), (40.85, 9.66), (36.47, 1.97), (29.99, -5.27),
  (22.45, -12.05), (14.99, -18.46), (8.61, -24.46), (3.97, -29.84), (1.25, -34.19), (0.16, -37.05),
  (0.0, -38.05), (-0.16, -37.05), (-1.25, -34.19), (-3.97, -29.84), (-8.61, -24.46), (-14.99, -18.46),
  (-22.45, -12.05), (-29.99, -5.27), (-36.47, 1.97), (-40.85, 9.66), (-42.4, 17.6), (-40.85, 25.25),
  (-36.47, 31.83), (-29.99, 36.48), (-22.45, 38.53), (-14.99, 37.76), (-8.61, 34.56), (-3.97, 29.9),
  (-1.25, 25.11), (-0.16, 21.56), (-0.0, 20.25)]]
MENSAJE = [[(-44.0, 9.0), (-44.0, 36.0), (-25.0, 36.0)], [(-44.0, 23.04), (-28.8, 23.04)],
 [(-21.0, 36.0), (-21.0, 13.59), (-17.58, 9.0), (-5.42, 9.0), (-2.0, 13.59), (-2.0, 36.0)],
 [(21.0, 36.0), (5.8, 36.0), (2.0, 30.6), (2.0, 14.4), (5.8, 9.0), (21.0, 9.0)], [(25.0, 9.0), (25.0, 36.0)],
 [(44.0, 36.0), (25.0, 22.5), (44.0, 9.0)], [(-78.5, -3.0), (-69.0, -16.5), (-59.5, -3.0)],
 [(-69.0, -16.5), (-69.0, -30.0)],
 [(-51.7, -30.0), (-40.3, -30.0), (-36.5, -24.6), (-36.5, -8.4), (-40.3, -3.0), (-51.7, -3.0), (-55.5, -8.4),
  (-55.5, -24.6), (-51.7, -30.0)],
 [(-32.5, -3.0), (-32.5, -25.41), (-29.08, -30.0), (-16.92, -30.0), (-13.5, -25.41), (-13.5, -3.0)],
 [(13.5, -3.0), (32.5, -3.0)], [(23.0, -3.0), (23.0, -30.0)],
 [(40.3, -30.0), (51.7, -30.0), (55.5, -24.6), (55.5, -8.4), (51.7, -3.0), (40.3, -3.0), (36.5, -8.4),
  (36.5, -24.6), (40.3, -30.0)],
 [(63.3, -30.0), (74.7, -30.0), (78.5, -24.6), (78.5, -8.4), (74.7, -3.0), (63.3, -3.0), (59.5, -8.4),
  (59.5, -24.6), (63.3, -30.0)]]
TRAZOS = {1: CARA + BOCA_FELIZ, 2: CARA + BOCA_TRISTE, 3: CORAZON, 4: MENSAJE}

def gesto(p, ancho, alto):
    # Coordenadas en pixeles; angulos y distancias independientes de la mano usada.
    a = [(v.x * ancho, v.y * alto) for v in p]
    def dist(i, j):
        return math.dist(a[i], a[j])
    def ang(i, j, k):
        u = (a[i][0]-a[j][0], a[i][1]-a[j][1])
        v = (a[k][0]-a[j][0], a[k][1]-a[j][1])
        d = math.hypot(*u)*math.hypot(*v)
        if d < 1e-6:
            return 0
        return math.degrees(math.acos(max(-1,min(1,(u[0]*v[0]+u[1]*v[1])/d))))
    palma = max(dist(0,9), 1)
    def dedo(m,pip,dip,t):
        extendido = ang(m,pip,dip)>150 and ang(pip,dip,t)>150 and dist(0,t)>dist(0,pip)+.12*palma
        cerrado = ang(m,pip,dip)<135 or dist(0,t)<dist(0,pip)+.04*palma
        return 1 if extendido else (0 if cerrado else -1)
    dedos = tuple(dedo(*d) for d in [(5,6,7,8),(9,10,11,12),(13,14,15,16),(17,18,19,20)])
    dx,dy=a[4][0]-a[2][0],a[4][1]-a[2][1]
    pulgar = ang(2,3,4)>150 and dist(4,5)>.45*palma and dist(2,4)>.43*palma
    if dedos==(0,0,0,0) and pulgar and abs(dy)>1.35*abs(dx) and abs(dy)>.4*palma:
        return 1 if dy<0 else 2
    plegado = dist(4,5)<.55*palma or not pulgar
    if plegado and dedos==(1,1,0,0): return 3
    if plegado and dedos==(0,1,0,0): return 4
    return 0


class Temporizador:
    def __init__(self):
        self.reiniciar()

    def reiniciar(self):
        self.anterior = 0
        self.inicio = 0
        self.ultimo = None
        self.enviado = False

    def actualizar(self, k, ahora):
        # Reinicia si cambia el gesto, desaparece o se interrumpe la camara.
        if k != self.anterior or self.ultimo is None or ahora-self.ultimo > 1.0:
            self.inicio = ahora
        self.anterior = k
        self.ultimo = ahora
        segundos = min(TIEMPO, ahora-self.inicio) if k else 0
        if k and segundos >= TIEMPO and not self.enviado:
            self.enviado = True
            return segundos, k
        return segundos, 0


class App:
    def __init__(self, root):
        self.root = root
        root.title('EPSON EMOTION')
        self.cap = None
        self.esp = None
        self.activo = False
        self.temporizador = Temporizador()
        self.hands = mp.solutions.hands.Hands(max_num_hands=1,
            min_detection_confidence=0.7, min_tracking_confidence=0.7)
        self.com = tk.StringVar()
        self.camara = tk.StringVar(value='0')
        self.estado = tk.StringVar(value='Selecciona el COM Bluetooth saliente y abre la camara.')
        self.texto = tk.StringVar(value='Sin gesto')
        barra = ttk.Frame(root, padding=8)
        barra.pack()
        ttk.Label(barra, text='COM Bluetooth:').grid(row=0, column=0)
        self.lista = ttk.Combobox(barra, textvariable=self.com, width=12)
        self.lista.grid(row=0, column=1)
        ttk.Button(barra, text='Actualizar COM', command=self.puertos).grid(row=0, column=2)
        ttk.Label(barra, text='Camara:').grid(row=1, column=0)
        ttk.Entry(barra, textvariable=self.camara, width=15).grid(row=1, column=1)
        ttk.Button(barra, text='Abrir camara', command=self.abrir).grid(row=1, column=2)
        panel = ttk.Frame(root, padding=8)
        panel.pack()
        self.video = ttk.Label(panel, text='Camara cerrada')
        self.video.grid(row=0, column=0, padx=6)
        self.preview = tk.Canvas(panel, width=340, height=240, bg='white', highlightthickness=1)
        self.preview.grid(row=0, column=1, padx=6)
        ttk.Label(panel, text='Camara').grid(row=1, column=0)
        ttk.Label(panel, text='Vista previa del dibujo').grid(row=1, column=1)
        self.figura_previa = None
        self.dibujo(0)
        ttk.Label(root, textvariable=self.texto, font=('Arial', 14)).pack()
        self.progreso = ttk.Progressbar(root, maximum=TIEMPO, length=300)
        self.progreso.pack(pady=5)
        ttk.Button(root, text='Activar un gesto', command=self.activar).pack(pady=3)
        ttk.Button(root, text='Desactivar gestos', command=self.desactivar).pack(pady=3)
        ttk.Label(root, textvariable=self.estado, wraplength=480).pack(pady=8)
        self.puertos()
        root.protocol('WM_DELETE_WINDOW', self.cerrar)
        self.actualizar()

    def dibujo(self, k):
        if k == self.figura_previa:
            return
        self.figura_previa = k
        self.preview.delete('all')
        if not k:
            self.preview.create_text(170, 120, text='Sin gesto valido', fill='gray')
            return
        for trazo in TRAZOS[k]:
            coords = [v for x, y in trazo for v in (170 + 1.9*x, 120 - 1.9*y)]
            self.preview.create_line(*coords, fill='black', width=2)

    def puertos(self):
        self.lista['values'] = [p.device for p in list_ports.comports()]

    def abrir(self):
        self.desactivar()
        if self.cap is not None:
            self.cap.release()
        src = self.camara.get().strip()
        self.cap = cv2.VideoCapture(int(src) if src.isdigit() else src)
        if not self.cap.isOpened():
            self.cap.release()
            self.cap = None
            self.estado.set('No se pudo abrir la camara')
        else:
            self.estado.set('Camara lista. Activa un gesto con la celda despejada.')

    def activar(self):
        if self.activo:
            return
        if self.cap is None:
            self.estado.set('Abre la camara primero')
            return
        puerto = self.com.get().strip().upper()
        if not puerto.startswith('COM') or not puerto[3:].isdigit():
            self.estado.set('Selecciona el COM Bluetooth saliente')
            return
        try:
            if self.esp is None or not self.esp.is_open or self.esp.port != puerto:
                if self.esp is not None:
                    self.esp.close()
                self.esp = serial.Serial(puerto, 9600, write_timeout=2)
            self.temporizador.reiniciar()
            self.dibujo(0)
            self.activo = True
            self.estado.set('Mantén el gesto durante 5 segundos')
        except Exception as e:
            self.estado.set('Error de puerto: ' + str(e))

    def desactivar(self):
        self.activo = False
        self.temporizador.reiniciar()
        self.progreso['value'] = 0
        self.dibujo(0)
        self.estado.set('Gestos desactivados. No detiene movimientos del robot.')

    def enviar(self, k):
        self.activo = False  # Una sola orden por activacion; nunca repetir automaticamente.
        try:
            dato = str(k).encode('ascii')
            if self.esp.write(dato) != 1:
                raise IOError('No se escribio el byte completo')
            print('Enviado:', k, flush=True)
            self.estado.set(f'Enviado: {k}. Sin confirmacion del robot. Rearma solo cuando termine y limpies el tablero.')
        except Exception as e:
            self.estado.set('Error de envio: ' + str(e) + '. Revisa antes de rearmar.')

    def actualizar(self):
        if self.cap is not None:
            ok, frame = self.cap.read()
            if ok:
                frame = cv2.resize(cv2.flip(frame, 1), (480, 360))
                resultado = self.hands.process(cv2.cvtColor(frame, cv2.COLOR_BGR2RGB))
                k = 0
                if resultado.multi_hand_landmarks:
                    mano = resultado.multi_hand_landmarks[0]
                    k = gesto(mano.landmark, 480, 360)
                    mp.solutions.drawing_utils.draw_landmarks(frame, mano, mp.solutions.hands.HAND_CONNECTIONS)
                if not self.temporizador.enviado:
                    self.dibujo(k)
                segundos, orden = (self.temporizador.actualizar(k, time.monotonic()) if self.activo else (TIEMPO if self.temporizador.enviado else 0, 0))
                self.progreso['value'] = segundos
                if not self.temporizador.enviado or orden:
                    self.texto.set(f'{NOMBRES[k]}  {segundos:.1f}/5 s' if k else 'Sin gesto valido')
                if orden:
                    self.enviar(orden)
                imagen = ImageTk.PhotoImage(Image.fromarray(cv2.cvtColor(frame, cv2.COLOR_BGR2RGB)))
                self.video.configure(image=imagen)
                self.video.image = imagen
            else:
                self.desactivar()
                self.estado.set('Sin imagen de camara. Gestos desactivados.')
        self.root.after(30, self.actualizar)

    def cerrar(self):
        if self.cap is not None:
            self.cap.release()
        if self.esp is not None:
            self.esp.close()
        self.hands.close()
        self.root.destroy()

if __name__ == '__main__':
    root = tk.Tk()
    App(root)
    root.mainloop()