package com.touchhud;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.*;
import org.lwjgl.system.libffi.*;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/** Receives every finger from the launcher over its abstract unix socket, using libc through LWJGL (no native file). */
final class Proxy {
    interface Sink { void add(int id, float x, float y); void remove(int id); void clear(); }

    private static SharedLibrary libc;
    private static int fd = -1;
    private static ByteBuffer in;
    private static byte[] pending = new byte[0];
    static String error = "";

    static boolean connected() { return fd >= 0; }

    static void connect() {
        String name = System.getenv("TOUCH_CONTROLLER_PROXY_SOCKET");
        if (name == null || name.isEmpty()) { error = "turn on TouchController support in the launcher version settings"; return; }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            if (libc == null) libc = APIUtil.apiCreateLibrary("libc.so");
            int s = (int) call("socket", false, "iii", 1, 1, 0);
            if (s < 0) { error = "socket failed"; return; }
            byte[] n = name.getBytes(StandardCharsets.UTF_8);
            ByteBuffer addr = stack.calloc(110);
            addr.put(0, (byte) 1);                          // AF_UNIX; byte 2 stays 0 = abstract namespace
            for (int i = 0; i < n.length && i < 107; i++) addr.put(3 + i, n[i]);
            if ((int) call("connect", false, "ipi", s, MemoryUtil.memAddress(addr), 3 + n.length) != 0) {
                call("close", false, "i", s);
                error = "launcher socket not reachable";
                return;
            }
            fd = s;
            in = MemoryUtil.memAlloc(4096);
        } catch (Throwable t) { error = t.toString(); }
    }

    /** i = int, p = pointer / size_t */
    private static long call(String fn, boolean wideResult, String sig, long... args) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer types = stack.mallocPointer(args.length), values = stack.mallocPointer(args.length);
            for (int i = 0; i < args.length; i++) {
                boolean ptr = sig.charAt(i) == 'p';
                types.put(i, ptr ? LibFFI.ffi_type_pointer : LibFFI.ffi_type_sint32);
                ByteBuffer v = stack.malloc(8, 8);
                if (!ptr) v.putInt(0, (int) args[i]);
                else MemoryUtil.memPutAddress(MemoryUtil.memAddress(v), args[i]);
                values.put(i, MemoryUtil.memAddress(v));
            }
            FFICIF cif = FFICIF.malloc(stack);
            LibFFI.ffi_prep_cif(cif, LibFFI.FFI_DEFAULT_ABI, wideResult ? LibFFI.ffi_type_pointer : LibFFI.ffi_type_sint32, types);
            ByteBuffer result = stack.calloc(8, 8);
            LibFFI.ffi_call(cif, libc.getFunctionAddress(fn), result, values);
            return wideResult && Pointer.BITS64 ? result.getLong(0) : result.getInt(0);
        }
    }

    static void poll(Sink sink) {
        if (fd < 0) return;
        for (int round = 0; round < 16; round++) {
            long n = call("recv", true, "ippi", fd, MemoryUtil.memAddress(in), 4096, 0x40 /* don't wait */);
            if (n == 0) { call("close", false, "i", fd); fd = -1; error = "launcher closed the socket"; sink.clear(); return; }
            if (n < 0) return;
            ByteArrayOutputStream all = new ByteArrayOutputStream();
            all.write(pending, 0, pending.length);
            for (int i = 0; i < n; i++) all.write(in.get(i));
            byte[] data = all.toByteArray();
            int at = 0;
            while (at < data.length && at + 1 + (data[at] & 255) <= data.length) {
                int len = data[at] & 255;
                ByteBuffer m = ByteBuffer.wrap(data, at + 1, len);
                if (len >= 4) {
                    int type = m.getInt();
                    if (type == 1 && len == 16) sink.add(m.getInt(), m.getFloat(), m.getFloat());
                    else if (type == 2 && len == 8) sink.remove(m.getInt());
                    else if (type == 3) sink.clear();
                }
                at += 1 + len;
            }
            pending = java.util.Arrays.copyOfRange(data, at, data.length);
        }
    }
}
