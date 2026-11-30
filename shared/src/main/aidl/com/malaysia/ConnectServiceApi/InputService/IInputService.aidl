// Reverse-engineered from the ECARX E02 head unit's com.malaysia.ConnectService; transaction order
// must match the service. The service is exported and its ServiceProxy binds with extra
// ServiceName=InputService.
package com.malaysia.ConnectServiceApi.InputService;

import com.malaysia.ConnectServiceApi.InputService.IInputServiceCallback;

interface IInputService {
    int[] InputRegistCallback(in int[] keys, IInputServiceCallback callback);
    boolean InputUnregistCallback(IInputServiceCallback callback);
    boolean onKeyPressed(int key);
    boolean onKeyReleased(int key);
}
