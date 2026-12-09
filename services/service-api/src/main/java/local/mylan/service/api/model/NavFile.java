/*
 * Copyright 2025 Ruslan Kashapov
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
package local.mylan.service.api.model;

public class NavFile extends NavResource {

    private long size;
    private long modified;
    private FileType type;

    public NavFile() {
        // default
    }

    public NavFile(final String name, final long size, final long modified) {
        setName(name);
        this.size = size;
        this.modified = modified;
        type = FileType.fromFilename(name);
        setFile(true);
    }

    public FileType getType() {
        return type;
    }

    public void setType(final FileType type) {
        this.type = type;
    }

    public long getSize() {
        return size;
    }

    public void setSize(final long size) {
        this.size = size;
    }

    public long getModified() {
        return modified;
    }

    public void setModified(final long modified) {
        this.modified = modified;
    }
}
