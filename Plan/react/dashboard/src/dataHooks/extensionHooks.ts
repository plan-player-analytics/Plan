import { useSuspenseQuery } from '@tanstack/react-query';
import { ExtensionData } from './model/extension/ExtensionData';
import { baseAddress, staticSite } from '../service/backendConfiguration';

export const useExtensionGroupData = (server: string, groupName: string) => {
    return useSuspenseQuery({
        queryKey: ['extensionGroupData', server, groupName],
        queryFn: () => fetchExtensionGroupData(server, groupName),
    });
};

const fetchExtensionGroupData = async (
    server: string,
    groupName: string,
): Promise<ExtensionData[]> => {
    let url = `/v1/extensionGroupData?server=${encodeURIComponent(server)}&group=${encodeURIComponent(groupName)}`;
    if (staticSite) {
        url = `/data/extensionGroupData-${encodeURIComponent(server)}-${encodeURIComponent(groupName)}.json`;
    }

    const response = await fetch(baseAddress + url);
    if (!response.ok) {
        throw {
            status: response.status,
            message: response.statusText,
            url,
            data: response.body,
        };
    }

    const payload = (await response.json()) as { extensions?: ExtensionData[] };
    return payload.extensions ?? [];
};
