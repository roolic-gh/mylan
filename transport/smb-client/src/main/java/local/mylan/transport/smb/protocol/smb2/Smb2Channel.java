/*
 * Copyright 2026 Ruslan Kashapov
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package local.mylan.transport.smb.protocol.smb2;

/**
 * Addresses MS-SMB2 (# 2.2.19 SMB2 READ Request).
 */
public enum Smb2Channel {
    SMB2_CHANNEL_NONE(0x00000000),
    SMB2_CHANNEL_RDMA_V1(0x00000001),
    SMB2_CHANNEL_RDMA_V1_INVALIDATE(0x00000002);

    final int code;

    Smb2Channel(final int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public static Smb2Channel fromCode(final int code) {
        for (var c : values()) {
            if (c.code == code) {
                return c;
            }
        }
        return null;
    }
}
