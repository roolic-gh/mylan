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
 * SMB2 Query Info Type. Addresses MS-SMB2 (#2.2.37 SMB2 QUERY_INFO Request).
 */
public enum Smb2QueryInfoType {
    SMB2_0_INFO_FILE(0x01),
    SMB2_0_INFO_FILESYSTEM(0x02),
    SMB2_0_INFO_SECURITY(0x03),
    SMB2_0_INFO_QUOTA(0x04);

    final int code;

    Smb2QueryInfoType(final int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public static Smb2QueryInfoType fromCode(final int code) {
        for (var it : values()) {
            if (it.code == code) {
                return it;
            }
        }
        return null;
    }

}
