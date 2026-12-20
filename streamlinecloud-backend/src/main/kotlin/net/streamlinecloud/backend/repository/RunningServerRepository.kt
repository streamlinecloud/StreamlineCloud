package net.streamlinecloud.backend.repository

import net.streamlinecloud.api.server.StreamlineServer
import org.springframework.stereotype.Service

@Service
class RunningServerRepository {

    var runningServers: MutableList<StreamlineServer> = ArrayList()

}