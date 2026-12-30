#!/usr/bin/env python3
"""Optional host migration check. Run with independently built pinned Gambatte
and the mGBA probe executable. Only synthetic temporary test data is created."""
import argparse
import ctypes as C
import pathlib
import subprocess
import tempfile


class GameInfo(C.Structure):
    _fields_ = [("path", C.c_char_p), ("data", C.c_void_p),
                ("size", C.c_size_t), ("meta", C.c_char_p)]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--gambatte-library", type=pathlib.Path, required=True)
    parser.add_argument("--mgba-probe", type=pathlib.Path, required=True)
    args = parser.parse_args()
    probe = str(args.mgba_probe.resolve(strict=True))
    library = C.CDLL(str(args.gambatte_library.resolve(strict=True)))
    callback_type = C.CFUNCTYPE(C.c_bool, C.c_uint, C.c_void_p)

    @callback_type
    def environment(command, data):
        if command == 3 and data:  # RETRO_ENVIRONMENT_GET_CAN_DUPE
            C.cast(data, C.POINTER(C.c_bool))[0] = True
            return True
        return command == 10  # RETRO_ENVIRONMENT_SET_PIXEL_FORMAT

    library.retro_set_environment.argtypes = [callback_type]
    library.retro_set_environment.restype = None
    library.retro_init.restype = None
    library.retro_load_game.argtypes = [C.POINTER(GameInfo)]
    library.retro_load_game.restype = C.c_bool
    library.retro_get_memory_data.argtypes = [C.c_uint]
    library.retro_get_memory_data.restype = C.c_void_p
    library.retro_get_memory_size.argtypes = [C.c_uint]
    library.retro_get_memory_size.restype = C.c_size_t
    library.retro_unload_game.restype = None
    library.retro_deinit.restype = None

    with tempfile.TemporaryDirectory(prefix="mochi-gb-sram-probe-") as temp:
        rom_path = pathlib.Path(temp, "synthetic.gb")
        save_path = pathlib.Path(temp, "synthetic.sav")
        subprocess.run([probe, "--write-probe-rom", str(rom_path)], check=True, timeout=30)
        rom = rom_path.read_bytes()
        buffer = C.create_string_buffer(rom)
        info = GameInfo(str(rom_path).encode(), C.cast(buffer, C.c_void_p), len(rom), None)
        library.retro_set_environment(environment)
        library.retro_init()
        loaded = False
        try:
            if not library.retro_load_game(C.byref(info)):
                raise RuntimeError("Gambatte rejected synthetic cartridge")
            loaded = True
            # Gambatte's libretro SAVE_RAM accessors use the same
            # savedata_ptr/savedata_size as Mochi's old JNI bridge.
            size = library.retro_get_memory_size(0)
            address = library.retro_get_memory_data(0)
            if size != 8192 or not address:
                raise RuntimeError(f"Unexpected legacy SRAM: {size} bytes")
            pattern = bytes((i * 13 + 19) & 255 for i in range(size))
            C.memmove(address, pattern, size)
            save_path.write_bytes(C.string_at(address, size))
        finally:
            if loaded:
                library.retro_unload_game()
            library.retro_deinit()
        subprocess.run([probe, "--verify-legacy-sram", str(save_path)], check=True, timeout=30)


if __name__ == "__main__":
    main()
