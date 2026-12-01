import React, { useMemo, useState } from 'react';
import { Col, Modal, Row } from 'react-bootstrap';
import { useTranslation } from 'react-i18next';
import { useParams } from 'react-router';
import {
    ExtensionData,
    ExtensionTab,
} from '../../dataHooks/model/extension/ExtensionData';
import { useExtensionGroupData } from '../../dataHooks/extensionHooks';
import { useMetadata } from '../../hooks/metadataHook';
import { usePlayer } from '../../views/layout/PlayerPage';
import { ExtensionCardContent } from './ExtensionCard';
import { CardSection } from '../cards/CardSection';
import { ChartLoader } from '../navigation/Loader';
import { ErrorViewBody, PlanError } from '../../views/ErrorView';
import ModalCloseButton from '../input/button/ModalCloseButton';
import ErrorBoundary from '../ErrorBoundary';
import { computeLayoutWidths } from '../../dataHooks/model/extension/ExtensionLayoutWidths';
import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';
import { faSearch, faUsers } from '@fortawesome/free-solid-svg-icons';
import ExtensionTable from './ExtensionTable';
import ActionButton from '../input/button/ActionButton';
import QueryPlayerListModal from '../modal/QueryPlayerListModal';
import { postQuery } from '../../service/queryService';
import { QueryResult } from '../../hooks/model/QueryResult';
import { staticSite } from '../../service/backendConfiguration';

type Props = {
    uuid: string;
    tab: ExtensionTab;
    width: number;
    pluginName: string;
};

export const GroupsTable = ({ uuid, tab, width, pluginName }: Props) => {
    const [selectedGroup, setSelectedGroup] = useState<{
        providerName: string;
        groupName: string;
    }>();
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

    const metadata = useMetadata();
    const { identifier, serverName } = useParams();
    const playerPayload = usePlayer() as {
        player?: { info: { uuid: string } };
    };
    const player = playerPayload?.player;
    const server = player
        ? serverName
        : identifier || (metadata?.loaded ? metadata.serverUUID : undefined);
    const serverUUID =
        metadata?.loaded && metadata.networkMetadata
            ? metadata.networkMetadata.servers.find(
                  (candidate) =>
                      candidate.serverName === server ||
                      candidate.serverUUID === server,
              )?.serverUUID
            : undefined;
    const serverIdentifier = serverUUID || server;
    const currentServerName =
        metadata?.loaded && serverIdentifier
            ? metadata.networkMetadata?.servers.find(
                  (candidate) =>
                      candidate.serverUUID === serverIdentifier ||
                      candidate.serverName === serverIdentifier,
              )?.serverName ||
              (metadata.serverUUID === serverIdentifier
                  ? metadata.serverName
                  : undefined) ||
              serverName ||
              serverIdentifier
            : serverName || serverIdentifier;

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
                            onFirstColumnClick={
                                serverIdentifier
                                    ? (groupName) =>
                                          setSelectedGroup({
                                              providerName: table.tableName,
                                              groupName,
                                          })
                                    : undefined
                            }
                        />
                    </CardSection>
                </Col>
            ))}
            {selectedGroup && serverIdentifier && (
                <ExtensionGroupModal
                    server={serverIdentifier}
                    serverName={currentServerName || serverIdentifier}
                    pluginName={pluginName}
                    providerName={selectedGroup.providerName}
                    groupName={selectedGroup.groupName}
                    onHide={() => setSelectedGroup(undefined)}
                />
            )}
        </>
    );
};

type ModalProps = {
    server: string;
    serverName: string;
    pluginName: string;
    providerName: string;
    groupName: string;
    onHide: () => void;
};

const ExtensionGroupModal = ({
    server,
    serverName,
    pluginName,
    providerName,
    groupName,
    onHide,
}: ModalProps) => {
    const { t } = useTranslation();
    const metadata = useMetadata();
    const [queryOpen, setQueryOpen] = useState(false);
    const [queryData, setQueryData] = useState<QueryResult>();

    const openQuery = async () => {
        setQueryOpen(true);
        setQueryData(undefined);

        const loadedMetadata = metadata.loaded ? metadata : undefined;
        const networkServer = loadedMetadata?.networkMetadata?.servers.find(
            (candidate) =>
                candidate.serverUUID === server ||
                candidate.serverName === server,
        );
        const viewServers = networkServer
            ? [networkServer]
            : loadedMetadata &&
                (loadedMetadata.serverUUID === server ||
                    loadedMetadata.serverName === server)
              ? [
                    {
                        serverUUID: loadedMetadata.serverUUID,
                        serverName: loadedMetadata.serverName,
                        proxy: loadedMetadata.isProxy,
                    },
                ]
              : [];

        const formattedDate = (date: Date) =>
            `${String(date.getDate()).padStart(2, '0')}/${String(
                date.getMonth() + 1,
            ).padStart(2, '0')}/${date.getFullYear()}`;
        const now = new Date();
        const response = await postQuery({
            filters: [
                {
                    kind: `pluginGroups-${serverName} ${pluginName} ${providerName}`,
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
                servers: viewServers,
            },
        });
        if (response?.data) {
            setQueryData(response.data);
        } else {
            setQueryOpen(false);
        }
    };

    return (
        <>
            <Modal id='extension-group-modal' show onHide={onHide} size='xl' scrollable>
                <Modal.Header>
                    <Modal.Title>
                        <FontAwesomeIcon icon={faUsers} /> {groupName}
                    </Modal.Title>
                    {!staticSite && (
                        <ActionButton
                            className='ms-2'
                            title={t('html.query.title.text')}
                            onClick={openQuery}>
                            <FontAwesomeIcon icon={faSearch} />{' '}
                            {t('html.label.query')}
                        </ActionButton>
                    )}
                    <ModalCloseButton onClick={onHide} />
                </Modal.Header>
                {!queryOpen && (
                    <Modal.Body style={{ padding: 0, overflowX: 'hidden' }}>
                        <ErrorBoundary
                            fallbackFunction={(error) => (
                                <ErrorViewBody error={error as PlanError} />
                            )}>
                            <React.Suspense fallback={<ChartLoader />}>
                                <ExtensionGroupModalData
                                    server={server}
                                    groupName={groupName}
                                    pluginName={pluginName}
                                    providerName={providerName}
                                    noDataText={t('generic.noData')}
                                />
                            </React.Suspense>
                        </ErrorBoundary>
                    </Modal.Body>
                )}
            </Modal>
            <QueryPlayerListModal
                open={queryOpen}
                toggle={() => setQueryOpen(false)}
                queryData={queryData}
                title={`${t('html.query.title.text')}: ${groupName}`}
            />
        </>
    );
};

type ModalDataProps = {
    server: string;
    groupName: string;
    pluginName: string;
    providerName: string;
    noDataText: string;
};

const ExtensionGroupModalData = ({
    server,
    groupName,
    pluginName,
    providerName,
    noDataText,
}: ModalDataProps) => {
    const { data } = useExtensionGroupData(server, groupName, pluginName, providerName);
    const extensions = data as ExtensionData[];

    if (extensions.length === 0) return <p>{noDataText}</p>;

    extensions.forEach(
        (extension) => (extension.widths = computeLayoutWidths(extension)),
    );

    return (
        <Row>
            {extensions.map((extension) => (
                <Col
                    key={extension.extensionInformation.pluginName}
                    className='extension-wrapper'>
                    <ExtensionCardContent
                        extension={extension}
                        groupName={groupName}
                    />
                </Col>
            ))}
        </Row>
    );
};
