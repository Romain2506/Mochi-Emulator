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
