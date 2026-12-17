# MyLAN - LAN Media Share and Streaming Project

[![Java CI with Maven](https://github.com/roolic-gh/mylan/actions/workflows/maven.yml/badge.svg)](https://github.com/roolic-gh/mylan/actions/workflows/maven.yml)

**MyLAN** provides access to shared resources within the heterogenous 
LAN through web interface. Once resource is shared by owner it became 
available for content browsing, file downloads and streaming from any device 
within entire LAN.

![MyLan Protocols diagram](./docs/diagrams/mylan-protocols-diagram.png)

The project is a [Netty](https://netty.io) based networking sandbox. No artifact planned 
to be published. The project expected to be built and run locally in a home LAN. 

Project utilizes author experience (as a software developer) into a useful 
software product for home usage. It also can be used as a reference for variety 
of approaches and solutions java developers do. Some may find it useful.

### Roadmap and development progress

In progress

- [x] [User Management](docs/design-user-mgmt.md)
- [x] LAN Device discovery
- [x] SMB Client (partially)
- [ ] NFS Client
- [x] [Device Account Management](docs/design-resources.md#device-accounts)
- [x] Browsing remote device (SMB only)
- [x] [Shares and bookmarks](docs/design-resources.md#shared-resources)
- [x] Download (server local only)
- [ ] Stream media from remote device

### Source code mirrors

* [Github](https://github.com/roolic-gh/mylan)
* [Codeberg](https://codeberg.org/roolic/mylan)

### More to read

* [Documentation](docs/index.md)
* [References](docs/refs.md)

