import { useMemo, useState } from 'react';
import { Col } from 'react-bootstrap';
import { useTranslation } from 'react-i18next';
import {
    ExtensionTab,
    ExtensionTableData,
} from '../../dataHooks/model/extension/ExtensionData';
import { useCurrentServer } from '../../hooks/useCurrentServer';
import { CardSection } from '../cards/CardSection';
import ExtensionTable from './ExtensionTable';
import QueryPlayerListModal from '../modal/QueryPlayerListModal';
import { postQuery } from '../../service/queryService';
import { QueryResult } from '../../hooks/model/QueryResult';
import { staticSite } from '../../service/backendConfiguration';
import { ExtensionGroupModal } from './ExtensionGroupModal';

type Props = {
    uuid: string;
    tab: ExtensionTab;
    width: number;
    pluginName: string;
};

export const ExtensionGroupsTable = ({
    uuid,
    tab,
    width,
    pluginName,
}: Props) => {
    const { t } = useTranslation();
    const [selectedGroup, setSelectedGroup] = useState<{
        providerName: string;
        groupName: string;
    }>();
    const [queryGroup, setQueryGroup] = useState<string>();
    const [queryData, setQueryData] = useState<QueryResult>();
    const groups = useMemo(
        () =>
            (tab.groupsData || []).map((table) => ({
                table,
                rows: table.table.rows.filter(
                    (row) => String(row[0]?.value ?? '').length > 0,
                ),
            })),
        [tab.groupsData],
    );

    const { serverUUID, serverName, server } = useCurrentServer();

    const openGroupModal = (table: ExtensionTableData) => {
        return serverUUID
            ? (groupName: string) =>
                  setSelectedGroup({
                      providerName: table.tableName,
                      groupName,
                  })
            : undefined;
    };

    const openQuery = (provderName: string) => async (groupName: string) => {
        if (!serverUUID) return;

        setQueryGroup(groupName);
        setQueryData(undefined);

        const formattedDate = (date: Date) =>
            `${String(date.getDate()).padStart(2, '0')}/${String(
                date.getMonth() + 1,
            ).padStart(2, '0')}/${date.getFullYear()}`;
        const now = new Date();
        const response = await postQuery({
            filters: [
                {
                    kind: `pluginGroups-${serverName || serverUUID} ${pluginName} ${provderName}`,
                    parameters: {
                        selected: JSON.stringify([groupName]),
                    },
                },
            ],
            view: {
                afterDate: '01/01/1970',
                afterTime: '00:00',
                beforeDate: formattedDate(now),
                beforeTime: '23:59',
                servers: [server],
            },
        });
        if (response?.data) {
            setQueryData(response.data);
        } else {
            setQueryGroup(undefined);
        }
    };

    return (
        <>
            {groups.map(({ table, rows }) => (
                <Col
                    key={table.tableName}
                    md={width}
                    className={'extension-section-wrapper-' + uuid}>
                    <CardSection noPadding>
                        <ExtensionTable
                            table={{
                                ...table,
                                table: { ...table.table, rows },
                            }}
                            onFirstColumnClick={openGroupModal(table)}
                            onSecondColumnClick={
                                !staticSite && serverUUID
                                    ? openQuery(table.tableName)
                                    : undefined
                            }
                        />
                    </CardSection>
                </Col>
            ))}
            {selectedGroup && serverUUID && (
                <ExtensionGroupModal
                    pluginName={pluginName}
                    providerName={selectedGroup.providerName}
                    groupName={selectedGroup.groupName}
                    openQuery={() =>
                        openQuery(selectedGroup.providerName)(
                            selectedGroup.groupName,
                        )
                    }
                    hide={!!queryGroup}
                    onHide={() => setSelectedGroup(undefined)}
                />
            )}
            <QueryPlayerListModal
                open={!!queryGroup}
                toggle={() => setQueryGroup(undefined)}
                queryData={queryData}
                title={
                    queryGroup
                        ? `${t('html.query.title.text')}: ${queryGroup}`
                        : undefined
                }
            />
        </>
    );
};
