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

import local.mylan.transport.smb.protocol.Flags;

/**
 * Read Flags. Addresses MS-SMB2 (# 2.2.19 SMB2 READ Request).
 */
public enum Smb2ReadFlags implements Flags.BitMaskProvider {
    SMB2_READFLAG_READ_UNBUFFERED(0x01),
    SMB2_READFLAG_REQUEST_COMPRESSED(0x02);

    final int mask;

    Smb2ReadFlags(final int mask) {
        this.mask = mask;
    }

    @Override
    public int mask() {
        return mask;
    }
}
