/* apktank/legacy: posix_memalign() for Android 4.1 (API 16), whose libc has it only from
 * API 17. Bionic's memalign() is there from the start and its blocks go back with free(),
 * as posix_memalign's must. (The sim's 64-byte aligned buffers: sim/main.c, selftest_tree.c) */
#include <android/api-level.h>
#if __ANDROID_API__ < 17
#include <errno.h>
#include <malloc.h>
#include <stddef.h>

int posix_memalign(void **out, size_t align, size_t size)
{
    if (align < sizeof(void *) || (align & (align - 1)) != 0) return EINVAL;
    void *p = memalign(align, size);
    if (!p) return ENOMEM;
    *out = p;
    return 0;
}
#endif
