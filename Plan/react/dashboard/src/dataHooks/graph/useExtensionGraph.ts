import { useQuery } from '@tanstack/react-query';
import { ExtensionGraph } from '../model/extension/ExtensionGraph';
import { useNavigation } from '../../hooks/navigationHook';
import { useEffect, useRef } from 'react';
import { staticSite } from '../../service/backendConfiguration';

type Props = {
    graph: string;
    server: string;
    player?: string;
    groupName?: string;
};

export const useExtensionGraph = ({ graph, server, player, groupName }: Props) => {
    const { updateRequested } = useNavigation() as { updateRequested: number };
    const prevUpdateRef = useRef<number | undefined>(undefined);
    const query = useQuery({
        queryKey: ['extensionGraph', graph, server, player, groupName],
        queryFn: () => getExtensionGraph(graph, server, player, groupName),

        enabled: true,
    });
    useEffect(() => {
        if (prevUpdateRef.current && prevUpdateRef.current <= updateRequested) {
            query.refetch();
        }
        prevUpdateRef.current = updateRequested;
    }, [updateRequested]);
    return query;
};

async function getExtensionGraph(
    graph: string,
    server: string,
    player?: string,
    groupName?: string,
) {
    const staticUrl = player
        ? `/player/${player}/extensionGraph-${graph}_${server}_${player}.json`
        : groupName
          ? `/data/extensionGraph-${graph}_${server}_${groupName}.json`
          : `/data/extensionGraph-${graph}_${server}.json`;

    const playerParam = player ? `&player=${player}` : '';
    const groupParam = groupName ? `&group=${encodeURIComponent(groupName)}` : '';
    const url = staticSite
        ? staticUrl
        : `/v1/extensionGraph?graph=${encodeURIComponent(graph)}&server=${encodeURIComponent(server)}${playerParam}${groupParam}`;
    const response = await fetch(url);
    if (!response.ok)
        throw {
            status: response.status,
            message: response.statusText,
            data: response.body,
        };
    return (await response.json()) as Promise<ExtensionGraph>;
}
