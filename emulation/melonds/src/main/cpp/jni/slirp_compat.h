#pragma once
#include <string.h>
#define G_LOG_DOMAIN "Slirp"
#include <glib.h>
#undef GLIB_SIZEOF_VOID_P
#define GLIB_SIZEOF_VOID_P __SIZEOF_POINTER__
#undef G_STATIC_ASSERT
#define G_STATIC_ASSERT(expr) _Static_assert((expr), #expr)
#ifndef G_SIZEOF_MEMBER
#define G_SIZEOF_MEMBER(type, member) sizeof(((type*)0)->member)
#endif
