# Sistem Integrat de Management Gym - Gym Booking

## Funcționalități principale

### 1. Sistem de rezervări în avans
- Rezervă intervale de timp specifice (ex: 14:00-15:00)
- Vizualizare intervale rezervate pentru ziua curentă
- Validare automată pentru overlap-uri
- Previne rezervări în trecut

### 2. Sesiuni instant (Walk-in)
- Start sesiune imediat dacă aparatul e liber
- Sesiune automată pentru cei cu rezervare activă
- Coadă automată dacă aparatul e ocupat
- Timer live pentru sesiunea curentă

### 3. Integrare rezervări + sesiuni
- Când există rezervare activă, doar persoana cu rezervarea poate porni sesiunea
- Timer-ul arată timpul rămas din rezervare
- După expirare: 5 minute pauză automată (grace period)
- Status în timp real (LIBER, OCUPAT, PAUZĂ, MENTENANȚĂ)

### 4. Analytics și raportare
- Număr total rezervări pe zi
- Utilizare pe intervale orare (8:00-22:00)
- Număr total utilizări
- Dimensiune coadă curentă

## Cum funcționează sistemul integrat

### Scenariul 1: Cu rezervare
1. Raluca rezervă treadmill pentru 14:00-15:00
2. La 14:00, aparatul devine automat OCUPAT
3. Raluca scanează QR-ul și introduce numele "Raluca"
4. Click "Start sesiune" → sesiunea pornește automat
5. Timer-ul arată 60:00 (timpul rămas din rezervare)
6. La 15:00, sesiunea expiră automat
7. 5 minute pauză (15:00-15:05)
8. La 15:05, aparatul devine LIBER

### Scenariul 2: Fără rezervare (Walk-in)
1. Andrei vine la sală fără rezervare
2. Scanează QR-ul treadmill
3. Introduce numele "Andrei"
4. Click "Start sesiune"
5. Dacă aparatul e liber → sesiune pornește (max 60 min)
6. Dacă e ocupat → intră automat în coadă

### Scenariul 3: Cineva încearcă să folosească aparatul rezervat
1. Treadmill e rezervat de Raluca pentru 14:00-15:00
2. Andrei încearcă să pornească sesiunea la 14:10
3. Sistemul afișează: "REZERVAT DE: Raluca"
4. Andrei nu poate porni sesiunea

## Endpoint-uri API

### GET `/api/session/status?equipment={name}`
Status în timp real al echipamentului.

**Răspuns:**
```json
{
  "queueSize": 2,
  "remainingSec": 3540,
  "usageCount": 15,
  "status": "OCUPAT",
  "currentUser": "Raluca"
}
```

**Status-uri posibile:**
- `LIBER` - disponibil pentru utilizare
- `OCUPAT` - în utilizare (rezervare sau walk-in)
- `PAUZA` - grace period de 5 minute
- `MENTENANTA` - indisponibil pentru mentenanță

### POST `/api/session/start`
Pornește o sesiune (rezervare sau walk-in).

**Request:**
```json
{
  "equipment": "treadmill",
  "name": "Raluca"
}
```

**Răspunsuri:**
- `STARTED` - sesiune pornită cu succes
- `IN_COADA` - aparat ocupat, adăugat în coadă
- `ASTEPTA_COADA` - există coadă, așteaptă rândul
- `REZERVAT DE: {nume}` - aparat rezervat de altcineva
- `PAUZA 5 MINUTE` - în grace period
- `APARAT IN MENTENANTA` - indisponibil

### GET `/api/session/reservations?equipment={name}`
Lista rezervărilor pentru ziua curentă.

**Răspuns:**
```json
[
  {
    "id": 1,
    "name": "Raluca",
    "startTime": "2026-02-22T14:00:00",
    "endTime": "2026-02-22T15:00:00"
  }
]
```

### POST `/api/session/reserve`
Creează o rezervare nouă.

**Request:**
```json
{
  "equipment": "treadmill",
  "name": "Raluca",
  "startTime": "2026-02-22T14:00",
  "endTime": "2026-02-22T15:00"
}
```

**Răspunsuri:**
- `200 OK` cu body `"REZERVAT"` - succes
- `400 Bad Request` cu mesaj de eroare

### GET `/api/session/analytics?equipment={name}`
Analytics și statistici de utilizare.

**Răspuns:**
```json
{
  "totalBookingsToday": 8,
  "utilizationByHour": {
    "8": 1,
    "9": 2,
    "10": 3,
    ...
  },
  "totalUsageCount": 15,
  "currentQueueSize": 2
}
```

## Interfață utilizator

### Pagina QR (`/qr/{equipment}`)
Conține două secțiuni:

1. **Card sesiune** (stânga)
   - Input nume
   - Buton "Start sesiune"
   - Timer live
   - Status și informații
   - Explicații despre funcționare

2. **Card rezervări** (dreapta)
   - Formular rezervare nouă
   - Lista intervalelor rezervate azi
   - Refresh automat la 5 secunde

## Reguli de business

### Rezervări
- Minim 1 minut între start și end
- Nu se pot face rezervări în trecut
- Nu se pot suprapune rezervări
- Verificare automată disponibilitate

### Sesiuni
- Sesiune cu rezervare: durează exact cât rezervarea
- Sesiune walk-in: max 60 minute
- Grace period: 5 minute după fiecare sesiune
- Coadă automată când e ocupat

### Prioritate
1. Rezervări active (prioritate maximă)
2. Primul din coadă
3. Walk-in când e liber

## Exemple de utilizare

### Rezervare pentru azi la 14:00-15:00
1. Accesează `http://localhost:8081/qr/treadmill`
2. În cardul "Rezervări", completează:
   - Numele: "Raluca"
   - Ora început: azi la 14:00
   - Ora sfârșit: azi la 15:00
3. Click "Rezervă interval"
4. Rezervarea apare în lista "Intervale rezervate azi"

### Start sesiune cu rezervare
1. La 14:00, accesează `http://localhost:8081/qr/treadmill`
2. În cardul "Sesiune", completează numele: "Raluca"
3. Click "Start sesiune"
4. Sesiunea pornește automat pentru 60 minute

### Start sesiune walk-in
1. Accesează `http://localhost:8081/qr/treadmill`
2. Completează numele tău
3. Click "Start sesiune"
4. Dacă e liber → sesiune pornește
5. Dacă e ocupat → intri în coadă

## Cerințe îndeplinite

✅ Assign QR codes to equipment (fiecare echipament are URL unic)
✅ Set maximum usage times per session (60 min)
✅ View real-time equipment utilization rates (endpoint analytics)
✅ Generate usage analytics per time slot (utilizare pe ore)
✅ Scan equipment QR to start session (pagina QR)
✅ Real-time countdown timer during workout (timer live)
✅ Automatic release when time expires (expirare automată)
✅ Queue notification when waiting for equipment (coadă automată)
✅ Automatic equipment availability updates (status în timp real)
✅ Grace period handling (5 min între sesiuni)
✅ Equipment maintenance status flags (flag mentenanță)

