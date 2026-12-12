import { useMemo } from 'react';
import { useParams } from 'react-router';
import { useMetadata } from './metadataHook';

export const useCurrentServer = () => {
    const metadata = useMetadata();
    const { identifier, serverName: routeServerName } = useParams();

    return useMemo(() => {
        const server =
            routeServerName ||
            identifier ||
            (metadata.loaded ? metadata.serverUUID : undefined);
        const networkServer =
            metadata.loaded && server
                ? metadata.networkMetadata?.servers.find(
                      (candidate) =>
                          candidate.serverUUID === server ||
                          candidate.serverName === server,
                  )
                : undefined;
        const serverUUID =
            networkServer?.serverUUID ||
            (metadata.loaded && routeServerName === metadata.serverName
                ? metadata.serverUUID
                : server);
        const serverName =
            networkServer?.serverName ||
            (metadata.loaded && metadata.serverUUID === serverUUID
                ? metadata.serverName
                : serverUUID);

        return { serverUUID, serverName, server: networkServer };
    }, [identifier, metadata, routeServerName]);
};
