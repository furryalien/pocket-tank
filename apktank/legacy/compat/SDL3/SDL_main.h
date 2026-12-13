/* apktank/legacy: <SDL3/SDL_main.h> on SDL2 2.26. SDL2's Java glue calls SDL_main()
 * in libmain.so; apktank/platform/android_main.c's main() becomes it, as with SDL3. */
#ifndef PT_SDL3_ON_SDL2_MAIN_H
#define PT_SDL3_ON_SDL2_MAIN_H
#include <SDL3/SDL.h>
#undef main
#define main SDL_main
extern SDLMAIN_DECLSPEC int SDLCALL SDL_main(int argc, char *argv[]);
#endif
