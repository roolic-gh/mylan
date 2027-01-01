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
package local.mylan.transport.smb.protocol.fscc;

/**
 * Addresses MS-FSCC #2.4.3 FileAlignmentInformation.
 */
public enum FileAlignment {
    FILE_BYTE_ALIGNMENT(0x00000000),
    FILE_WORD_ALIGNMENT(0x00000001),
    FILE_LONG_ALIGNMENT(0x00000003),
    FILE_QUAD_ALIGNMENT(0x00000007),
    FILE_OCTA_ALIGNMENT(0X0000000F),
    FILE_32_BYTE_ALIGNMENT(0X0000001F),
    FILE_64_BYTE_ALIGNMENT(0X0000003F),
    FILE_128_BYTE_ALIGNMENT(0X0000007F),
    FILE_256_BYTE_ALIGNMENT(0X000000FF),
    FILE_512_BYTE_ALIGNMENT(0X000001FF);

    final int code;

    FileAlignment(final int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public static FileAlignment fromCode(final int code) {
        for (var fa : values()) {
            if (fa.code == code) {
                return fa;
            }
        }
        return null;
    }
}
