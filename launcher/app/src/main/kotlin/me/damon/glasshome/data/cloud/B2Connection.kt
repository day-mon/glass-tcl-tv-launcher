package me.damon.glasshome.data.cloud

/** The saved configuration, and the key each kind of work is allowed to use. */
class B2Connection(
    private val store: B2ConfigStore,
    private val transport: B2Transport
)
{
    fun saved(): B2Config? = store.read()

    fun save(config: B2Config)
    {
        store.write(config)
    }

    fun require(): B2Config = saved() ?: throw CloudErrors.notConfigured()

    fun paths(): B2Paths = B2Paths(require())

    fun readKey(): B2Key = require().read

    fun managerKey(): B2Key = require().manager ?: throw CloudErrors.managerKeyMissing()

    suspend fun verify(config: B2Config)
    {
        transport.verify(config, config.read)
        config.manager?.let { transport.verify(config, it) }
    }
}
