package com.zaswix.dualfiles.shizuku;

/**
 * File operations that run INSIDE the Shizuku shell process (uid 2000), which can reach
 * <storage>/Android/data and <storage>/Android/obb on Android 11-15.
 *
 * Result codes (int): 0 = OK, 1 = path not allowed, 2 = not found, 3 = destination exists,
 * 4 = I/O error, 5 = verification failed (nothing was removed), 6 = copied OK but the source
 * could not be fully removed (destination is kept).
 */
interface IPrivilegedFs {
    /** Required by Shizuku: the service must exit when asked. Transaction code is fixed. */
    void destroy() = 16777114;

    /** Records are separated by ASCII 0x1E, fields by ASCII 0x1F: type(D/F), size, lastModified, name. Null on failure. */
    String list(String dirPath);

    boolean exists(String path);
    long sizeOf(String path);

    int copy(String src, String dst);
    int move(String src, String dst);
    int delete(String path);
    int mkdirs(String path);
    int rename(String path, String newName);
}
