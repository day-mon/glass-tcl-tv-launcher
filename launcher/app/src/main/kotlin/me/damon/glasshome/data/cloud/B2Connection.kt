package me.damon.glasshome.data.cloud

/** The saved configuration, and the session that proves it works. */
class B2Connection(
    private val store: B2ConfigStore,
    private val transport: B2Transport
)
{
    @Volatile private var authorized: B2Session? = null

    fun saved(): B2Config? = store.read()

    fun save(config: B2Config)
    {
        store.write(config)
    }

    fun remember(session: B2Session)
    {
        authorized = session
    }

    fun require(): B2Config = saved() ?: throw CloudErrors.notConfigured()

    fun paths(): B2Paths = B2Paths(require())

    suspend fun session(): B2Session
    {
        val config = require()
        return authorized?.takeIf { it.config == config }
            ?: transport.authorize(config).also { authorized = it }
    }
}
