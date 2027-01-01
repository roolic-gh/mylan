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
 * SMB2 Query Additional Info Flags. Addresses MS-SMB2 (#2.2.37 SMB2 QUERY_INFO Request).
 */
public enum Smb2QueryAdditionalInfoFlags implements Flags.BitMaskProvider {
    OWNER_SECURITY_INFORMATION(0x00000001),
    GROUP_SECURITY_INFORMATION(0x00000002),
    DACL_SECURITY_INFORMATION(0x00000004),
    SACL_SECURITY_INFORMATION(0x00000008),
    LABEL_SECURITY_INFORMATION(0x00000010),
    ATTRIBUTE_SECURITY_INFORMATION(0x00000020),
    SCOPE_SECURITY_INFORMATION(0x00000040),
    BACKUP_SECURITY_INFORMATION(0x00010000);

    private final int mask;

    Smb2QueryAdditionalInfoFlags(int mask) {
        this.mask = mask;
    }

    @Override
    public int mask() {
        return mask;
    }
}
