#pragma once
#include <string.h>
#ifndef G_SIZEOF_MEMBER
#define G_SIZEOF_MEMBER(type, member) sizeof(((type*)0)->member)
#endif
