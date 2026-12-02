#include "leaks.hpp"

std::vector<ptr> mallocList;
/* Exclude tracker bookkeeping and report formatting from leak tracking. */
static thread_local bool g_trackingInternal = false;
extern bool testFailed;

bool operator==(ptr const & p1, ptr const & p2)
{
    return (p1.p == p2.p);
}

#ifdef __APPLE__
void * malloc(size_t size)
#endif
#ifdef __unix__
void * malloc(size_t size) throw()
#endif
{
    void *(*libc_malloc)(size_t) = (void *(*)(size_t))dlsym(RTLD_NEXT, "malloc");
    void * p = libc_malloc(size);
    if (p && !g_trackingInternal)
    {
        g_trackingInternal = true;
        try
        {
            mallocListAdd(p, size);
        }
        catch (...)
        {
        }
        g_trackingInternal = false;
    }
    return (p);
}

#ifdef __APPLE__
void free(void * p)
#endif
#ifdef __unix__
void free(void * p) throw()
#endif
{
    void (*libc_free)(void*) = (void (*)(void *))dlsym(RTLD_NEXT, "free");
    if (!g_trackingInternal)
    {
        g_trackingInternal = true;
        libc_free(p);
        if (p)
            mallocListRemove(p);
        g_trackingInternal = false;
    }
    else
        libc_free(p);
}

void mallocListAdd(void * p, size_t size)
{
    mallocList.push_back(ptr(p, size));
}

void mallocListRemove(void * p)
{
    std::vector<ptr>::iterator it = find(mallocList.begin(), mallocList.end(), ptr(p));
    if (it != mallocList.end())
        mallocList.erase(it);
}

void showLeaks(void)
{
    bool wasTrackingInternal = g_trackingInternal;

    g_trackingInternal = true;
    if (mallocList.size() != 0)
    {
        testFailed = true;
        std::ostringstream ss; ss << FG_RED << "LEAKS.KO "; write(1, ss.str().c_str(), ss.str().size());
        std::vector<ptr>::iterator it = mallocList.begin(); std::vector<ptr>::iterator ite = mallocList.end();
        for (; it != ite; ++it)
            {std::ostringstream ss; ss << "[" << it->p << " : " << it->size << "] "; write(1, ss.str().c_str(), ss.str().size());}
        if (showTest) std::cout << ENDL;
    }
    mallocList.clear();
    g_trackingInternal = wasTrackingInternal;
}
