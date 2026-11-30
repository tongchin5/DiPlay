// Reverse-engineered from the ECARX E02 head unit's com.malaysia.ConnectService; method order must
// match the service's IInputServiceCallback (short, long, release, pressed, released).
package com.malaysia.ConnectServiceApi.InputService;

interface IInputServiceCallback {
    boolean onHkShortPress(int key);
    boolean onHkLongPress(int key);
    boolean onHkRelease(int key);
    boolean onKeyPressed(int key);
    boolean onKeyReleased(int key);
}
