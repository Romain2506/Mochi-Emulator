// The link runs on the core thread. No JNI reference survives a frame.
#include <jni.h>
#include <mgba/core/core.h>
#include <mgba/internal/gba/gba.h>
#include <mgba/internal/gba/io.h>
#include <mgba/internal/gba/sio.h>

struct Link {
    struct GBASIODriver driver;
    struct mTimingEvent event;
    bool host;
    JNIEnv* env;
    jobject cable;
    jmethodID exchange;
    jmethodID answer;
    uint16_t words[2];
};
static struct Link linkState;

static void finish(struct mTiming* timing, void* context, uint32_t late) {
    struct Link* link = context;
    struct GBASIO* sio = link->driver.p;
    if (sio->mode != SIO_MULTI) return;
    uint16_t* io = sio->p->memory.io;
    io[REG_SIOMULTI0 >> 1] = link->words[0];
    io[REG_SIOMULTI1 >> 1] = link->words[1];
    io[REG_SIOMULTI2 >> 1] = io[REG_SIOMULTI3 >> 1] = 0xffff;
    sio->siocnt &= ~0x80;
    sio->rcnt |= 1;
    if (sio->siocnt & 0x4000) GBARaiseIRQ(sio->p, GBA_IRQ_SIO, late);
}

static bool load(struct GBASIODriver* driver) {
    struct Link* link = (struct Link*)driver;
    if (driver->p->mode != SIO_MULTI) return true;
    driver->p->siocnt = (driver->p->siocnt & 0xff03) | (link->host ? 8 : 0x1c);
    driver->p->rcnt = (driver->p->rcnt & ~15) | (link->host ? 3 : 7);
    return true;
}

static bool unload(struct GBASIODriver* driver) {
    struct Link* link = (struct Link*)driver;
    mTimingDeschedule(&driver->p->p->timing, &link->event);
    return true;
}

static bool transfer(struct Link* link, int baud) {
    if (!link->cable) return false;
    struct GBASIO* sio = link->driver.p;
    jint out = sio->p->memory.io[REG_SIOMLT_SEND >> 1];
    JNIEnv* env = link->env;
    jint in = (*env)->CallIntMethod(env, link->cable, link->host ? link->exchange : link->answer, out);
    if ((*env)->ExceptionCheck(env) || in < 0) return false;
    link->words[0] = link->host ? out : in;
    link->words[1] = link->host ? in : out;
    sio->rcnt &= ~1;
    mTimingSchedule(&sio->p->timing, &link->event, GBASIOCyclesPerTransfer[baud][1]);
    return true;
}

static uint16_t writeRegister(struct GBASIODriver* driver, uint32_t reg, uint16_t value) {
    struct Link* link = (struct Link*)driver;
    if (reg != REG_SIOCNT || driver->p->mode != SIO_MULTI) return value;
    uint16_t flags = driver->p->siocnt & 0xbc;
    if (link->host && (value & 128) && !(flags & 128)) {
        flags |= transfer(link, value & 3) ? 128 : 64;
    }
    return (value & 0xff03) | flags;
}

bool beginCableFrame(struct mCore* core, JNIEnv* env, jobject cable, bool host) {
    if (!core || !cable) return false;
    struct GBA* gba = core->board;
    struct Link* link = &linkState;
    if (gba->sio.drivers.multiplayer != &link->driver) {
        *link = (struct Link){0};
        link->host = host;
        jclass cls = (*env)->GetObjectClass(env, cable);
        link->exchange = (*env)->GetMethodID(env, cls, "exchange", "(I)I");
        link->answer = (*env)->GetMethodID(env, cls, "answer", "(I)I");
        if (!link->exchange || !link->answer) return false;
        link->driver.load = load;
        link->driver.unload = unload;
        link->driver.writeRegister = writeRegister;
        link->event.context = link;
        link->event.callback = finish;
        link->event.name = "Mochi cable";
        link->event.priority = 0x80;
        // mGBA selects a newly installed driver when the old slot is null.
        struct GBASIODriver* previous = gba->sio.activeDriver;
        GBASIOSetDriver(&gba->sio, &link->driver, SIO_MULTI);
        if (gba->sio.mode != SIO_MULTI) gba->sio.activeDriver = previous;
    }
    link->env = env;
    link->cable = cable;
    if (!host && gba->sio.mode == SIO_MULTI && !(gba->sio.siocnt & 128) &&
        transfer(link, gba->sio.siocnt & 3)) gba->sio.siocnt |= 128;
    return true;
}

void endCableFrame(void) {
    linkState.env = NULL;
    linkState.cable = NULL;
}

// GB serial is byte-oriented. mGBA clocks the internal master itself.
// For a waiting external-clock partner, schedule the same eight bits.
#include <mgba/gb/interface.h>
#include <mgba/internal/gb/gb.h>
#include <mgba/internal/gb/io.h>
#include <mgba/internal/gb/sio.h>

struct PocketPort {
    struct GBSIODriver driver;
    struct PocketPort* peer;
    JNIEnv* env;
    jobject cable;
    jmethodID send, reply;
    bool waiting;
};
static struct PocketPort ports[2];

static void receiveByte(struct PocketPort* port, uint8_t value) {
    struct GBSIO* sio = port->driver.p;
    port->waiting = false;
    sio->pendingSB = value;
    sio->remainingBits = 8;
    mTimingDeschedule(&sio->p->timing, &sio->event);
    mTimingSchedule(&sio->p->timing, &sio->event, sio->period * (2 - sio->p->doubleSpeed));
}

static void pocketData(struct GBSIODriver* driver, uint8_t value) {
    (void)driver;
    (void)value;
}

static uint8_t pocketControl(struct GBSIODriver* driver, uint8_t value) {
    struct PocketPort* port = (struct PocketPort*)driver;
    port->waiting = (value & 0x81) == 0x80;
    if ((value & 0x81) != 0x81) return value;
    uint8_t out = driver->p->p->memory.io[GB_REG_SB];
    if (port->peer && port->peer->waiting) {
        driver->p->pendingSB = port->peer->driver.p->p->memory.io[GB_REG_SB];
        receiveByte(port->peer, out);
    } else if (port->cable) {
        JNIEnv* env = port->env;
        jint in = (*env)->CallIntMethod(env, port->cable, port->send, (jint)out);
        if (!(*env)->ExceptionCheck(env) && in >= 0) driver->p->pendingSB = (uint8_t)in;
    }
    return value;
}

static void installPort(struct mCore* core, struct PocketPort* port) {
    struct GB* gb = core->board;
    if (gb->sio.driver == &port->driver) return;
    *port = (struct PocketPort){0};
    port->driver.writeSB = pocketData;
    port->driver.writeSC = pocketControl;
    GBSIOSetDriver(&gb->sio, &port->driver);
}

void pairPorts(struct mCore* a, struct mCore* b) {
    installPort(a, ports);
    installPort(b, ports + 1);
    ports[0].peer = ports + 1;
    ports[1].peer = ports;
}

bool pocketFrame(struct mCore* core, JNIEnv* env, jobject cable) {
    installPort(core, ports);
    struct PocketPort* port = ports;
    if (!port->send || !port->reply) {
        jclass cls = (*env)->GetObjectClass(env, cable);
        port->send = (*env)->GetMethodID(env, cls, "exchange", "(I)I");
        if (!port->send) return false;
        port->reply = (*env)->GetMethodID(env, cls, "answer", "(I)I");
        if (!port->reply) return false;
    }
    if (port->waiting) {
        jint out = port->driver.p->p->memory.io[GB_REG_SB];
        jint in = (*env)->CallIntMethod(env, cable, port->reply, out);
        if ((*env)->ExceptionCheck(env)) return false;
        if (in >= 0) receiveByte(port, (uint8_t)in);
    }
    port->env = env;
    port->cable = cable;
    return true;
}

void finishPocketFrame(void) {
    ports[0].env = NULL;
    ports[0].cable = NULL;
}
